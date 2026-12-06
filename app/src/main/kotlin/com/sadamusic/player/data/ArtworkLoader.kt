package com.sadamusic.player.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import com.sadamusic.player.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections

/**
 * Zero-dependency, memory-bounded album art loader.
 * - Uses strict LruCache (~10 MB ceiling) keyed by album/size bucket so scrolling 5,000+ songs is effortless.
 * - Negative cache prevents repeated disk probes for songs without cover art.
 * - Supports MediaStore thumbnails (API 29+), albumArt URI decoding, and embedded ID3/Vorbis/MP4 covers.
 */
class ArtworkLoader(private val context: Context) {

    private val memoryCache: LruCache<String, Bitmap>
    private val missingKeys: MutableSet<String> = Collections.synchronizedSet(HashSet())

    init {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val cacheSizeKb = (maxKb / 16).coerceIn(4 * 1024, 12 * 1024)
        memoryCache = object : LruCache<String, Bitmap>(cacheSizeKb) {
            override fun sizeOf(key: String, value: Bitmap): Int =
                (value.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    fun clear() {
        memoryCache.evictAll()
        missingKeys.clear()
    }

    fun getCached(song: Song, sizePx: Int): Bitmap? {
        val key = cacheKey(song, sizePx)
        return memoryCache.get(key)
    }

    suspend fun loadArtwork(song: Song, sizePx: Int = 512): Bitmap? {
        val key = cacheKey(song, sizePx)
        memoryCache.get(key)?.let { return it }
        if (missingKeys.contains(key)) return null

        return withContext(Dispatchers.IO) {
            memoryCache.get(key)?.let { return@withContext it }
            if (missingKeys.contains(key)) return@withContext null

            val decoded = decodeSongArtwork(song, sizePx)
            if (decoded != null) {
                memoryCache.put(key, decoded)
            } else {
                missingKeys.add(key)
            }
            decoded
        }
    }

    private fun cacheKey(song: Song, sizePx: Int): String {
        val bucket = if (sizePx <= 192) "sm" else "lg"
        val idPart = if (song.albumId > 0L) "a_${song.albumId}" else "s_${song.id}"
        return "${idPart}_$bucket"
    }

    private fun decodeSongArtwork(song: Song, targetPx: Int): Bitmap? {
        val resolver = context.contentResolver

        // 1. Modern API 29+ fast OS thumbnail from the track content URI
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && MediaSecurity.isSafeLocalAudioUri(song.contentUri)) {
            val thumb = runCatching {
                resolver.loadThumbnail(Uri.parse(song.contentUri), Size(targetPx, targetPx), null)
            }.getOrNull()
            if (thumb != null) return thumb
        }

        // 2. MediaStore album art content URI with two-pass inSampleSize
        if (MediaSecurity.isSafeLocalAudioUri(song.albumArtUri)) {
            val fromAlbumUri = decodeStreamSampled(Uri.parse(song.albumArtUri), targetPx)
            if (fromAlbumUri != null) return fromAlbumUri
        }

        // 3. Embedded cover art via MediaMetadataRetriever (handles FLAC / M4A / MP3 tags)
        if (MediaSecurity.isSafeLocalAudioUri(song.contentUri)) {
            val embedded = decodeEmbeddedArtwork(Uri.parse(song.contentUri), targetPx)
            if (embedded != null) return embedded
        }

        return null
    }

    private fun decodeStreamSampled(uri: Uri, targetPx: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetPx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }.getOrNull()
    }

    private fun decodeEmbeddedArtwork(uri: Uri, targetPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val bytes = retriever.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetPx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqSize: Int): Int {
        var inSampleSize = 1
        val maxDim = maxOf(width, height)
        while ((maxDim / inSampleSize) > reqSize * 2) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }
}

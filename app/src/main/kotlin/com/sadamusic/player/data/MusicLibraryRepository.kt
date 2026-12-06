package com.sadamusic.player.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.sadamusic.player.model.Album
import com.sadamusic.player.model.Artist
import com.sadamusic.player.model.LibrarySnapshot
import com.sadamusic.player.model.MusicFolder
import com.sadamusic.player.model.Song
import com.sadamusic.player.model.SortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Ultra-fast, zero-network offline MediaStore indexer inspired by Auxio.
 * Queries MediaStore once on Dispatchers.IO and constructs Songs, Albums, Artists, and Folders in O(N).
 */
class MusicLibraryRepository(private val context: Context) {

    suspend fun scanLibrary(
        minDurationSec: Int = 5,
        sortOrder: SortOrder = SortOrder.TITLE,
        ascending: Boolean = true
    ): LibrarySnapshot = withContext(Dispatchers.IO) {
        val rawSongs = queryMediaStoreSongs(minDurationSec)
        val sortedSongs = sortSongs(rawSongs, sortOrder, ascending)
        buildSnapshot(sortedSongs)
    }

    fun sortSongs(songs: List<Song>, sortOrder: SortOrder, ascending: Boolean): List<Song> {
        val comparator: Comparator<Song> = when (sortOrder) {
            SortOrder.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.cleanTitle }
            SortOrder.ARTIST -> compareBy<Song, String>(String.CASE_INSENSITIVE_ORDER) { it.cleanArtist }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.cleanAlbum }
                .thenBy { it.trackNumber }
            SortOrder.ALBUM -> compareBy<Song, String>(String.CASE_INSENSITIVE_ORDER) { it.cleanAlbum }
                .thenBy { it.trackNumber }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.cleanTitle }
            SortOrder.DATE_ADDED -> compareBy<Song> { it.dateAddedSec }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.cleanTitle }
            SortOrder.DURATION -> compareBy<Song> { it.durationMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.cleanTitle }
        }
        return if (ascending) songs.sortedWith(comparator) else songs.sortedWith(comparator.reversed())
    }

    fun buildSnapshot(songs: List<Song>): LibrarySnapshot {
        val albums = songs
            .groupBy { it.albumId }
            .map { (albumId, albumSongs) ->
                val ordered = albumSongs.sortedWith(
                    compareBy<Song> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.cleanTitle }
                )
                val first = ordered.first()
                Album(
                    id = albumId,
                    name = first.cleanAlbum,
                    artist = first.cleanArtist,
                    year = ordered.maxOfOrNull { it.year } ?: 0,
                    artUri = first.albumArtUri,
                    songs = ordered
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

        val artists = songs
            .groupBy { it.cleanArtist }
            .map { (artistName, artistSongs) ->
                val ordered = artistSongs.sortedWith(
                    compareBy<Song, String>(String.CASE_INSENSITIVE_ORDER) { it.cleanAlbum }
                        .thenBy { it.trackNumber }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.cleanTitle }
                )
                Artist(
                    name = artistName,
                    albumCount = ordered.map { it.albumId }.distinct().size,
                    songs = ordered
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

        val folders = songs
            .groupBy { it.folderPath }
            .map { (path, folderSongs) ->
                val ordered = folderSongs.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.cleanTitle })
                MusicFolder(
                    path = path,
                    name = ordered.first().folderName,
                    songs = ordered
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

        return LibrarySnapshot(
            songs = songs,
            albums = albums,
            artists = artists,
            folders = folders
        )
    }

    private fun queryMediaStoreSongs(minDurationSec: Int): List<Song> {
        val resolver = context.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.SIZE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        val minDurationMs = (minDurationSec.coerceAtLeast(0) * 1000L)
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(minDurationMs.toString())

        val result = ArrayList<Song>(256)
        runCatching {
            resolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                }
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1

                val albumArtBase = Uri.parse("content://media/external/audio/albumart")

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val durationMs = cursor.getLong(durationCol)
                    if (durationMs < minDurationMs) continue

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    ).toString()
                    if (!MediaSecurity.isSafeLocalAudioUri(contentUri)) continue

                    val albumId = cursor.getLong(albumIdCol)
                    val artUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBase, albumId).toString()
                    } else ""

                    val rawRelPath = if (relPathCol >= 0) cursor.getString(relPathCol) else null
                    val folderSource = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        rawRelPath
                    } else {
                        rawRelPath?.substringBeforeLast('/', "Music")
                    }
                    val (folderPath, folderName) = MediaSecurity.normalizeFolderName(folderSource)

                    val rawArtist = cursor.getString(artistCol)
                    val cleanArtist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") {
                        "Unknown Artist"
                    } else {
                        MediaSecurity.sanitizeText(rawArtist, fallback = "Unknown Artist")
                    }

                    val rawAlbum = cursor.getString(albumCol)
                    val cleanAlbum = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") {
                        folderName
                    } else {
                        MediaSecurity.sanitizeText(rawAlbum, fallback = folderName)
                    }

                    val rawBitrateBps = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0
                    val sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val bitrateKbps = when {
                        rawBitrateBps > 0 -> rawBitrateBps / 1000
                        durationMs > 1000L && sizeBytes > 0L -> ((sizeBytes * 8L) / durationMs).toInt().coerceIn(32, 3000)
                        else -> 0
                    }

                    val rawTrack = cursor.getInt(trackCol)
                    val normalizedTrack = if (rawTrack >= 1000) rawTrack % 1000 else rawTrack

                    result.add(
                        Song(
                            id = id,
                            title = MediaSecurity.sanitizeText(cursor.getString(titleCol), fallback = "Untitled"),
                            artist = cleanArtist,
                            album = cleanAlbum,
                            albumId = albumId,
                            durationMs = durationMs,
                            trackNumber = normalizedTrack.coerceAtLeast(0),
                            year = cursor.getInt(yearCol).coerceAtLeast(0),
                            dateAddedSec = cursor.getLong(dateAddedCol).coerceAtLeast(0L),
                            mimeType = MediaSecurity.sanitizeText(cursor.getString(mimeCol), maxLength = 60),
                            bitrateKbps = bitrateKbps,
                            folderPath = folderPath,
                            folderName = folderName,
                            contentUri = contentUri,
                            albumArtUri = artUri,
                            sizeBytes = sizeBytes
                        )
                    )
                }
            }
        }
        return result
    }

    /**
     * Safely resolves an external local content:// URI opened via Android "Open with Sada".
     */
    suspend fun resolveExternalAudioUri(uri: Uri): Song? = withContext(Dispatchers.IO) {
        val uriString = uri.toString()
        if (!MediaSecurity.isSafeLocalAudioUri(uriString)) return@withContext null

        var displayName = "Audio File"
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val name = c.getString(0)
                    if (!name.isNullOrBlank()) {
                        displayName = MediaSecurity.sanitizeText(name.substringBeforeLast('.'), fallback = "Audio File")
                    }
                }
            }
        }

        val retriever = MediaMetadataRetriever()
        var title = displayName
        var artist = "Unknown Artist"
        var album = "External"
        var durationMs = 0L
        var bitrateKbps = 0
        var mimeType = context.contentResolver.getType(uri).orEmpty()

        try {
            retriever.setDataSource(context, uri)
            title = MediaSecurity.sanitizeText(
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                fallback = displayName
            )
            artist = MediaSecurity.sanitizeText(
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                fallback = "Unknown Artist"
            )
            album = MediaSecurity.sanitizeText(
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                fallback = "External"
            )
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            bitrateKbps = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0) / 1000
            if (mimeType.isBlank()) {
                mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty()
            }
        } catch (_: Exception) {
            // Keep safe fallbacks
        } finally {
            runCatching { retriever.release() }
        }

        val syntheticId = -(uriString.hashCode().toLong() and 0x7FFFFFFFL).coerceAtLeast(1L)
        Song(
            id = syntheticId,
            title = title,
            artist = artist,
            album = album,
            albumId = syntheticId,
            durationMs = durationMs,
            mimeType = MediaSecurity.sanitizeText(mimeType, maxLength = 60),
            bitrateKbps = bitrateKbps,
            folderPath = "External",
            folderName = "External",
            contentUri = uriString,
            albumArtUri = ""
        )
    }
}

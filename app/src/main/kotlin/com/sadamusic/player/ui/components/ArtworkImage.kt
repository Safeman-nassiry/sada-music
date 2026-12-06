package com.sadamusic.player.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sadamusic.player.data.ArtworkLoader
import com.sadamusic.player.model.Song
import com.sadamusic.player.ui.theme.StudioThemeSpec

/**
 * Lightweight, zero-dependency album art composable backed by Sada's bounded LruCache.
 */
@Composable
fun SongArtworkBox(
    song: Song?,
    artworkLoader: ArtworkLoader,
    theme: StudioThemeSpec,
    size: Dp,
    cornerRadius: Dp = 10.dp,
    decodePx: Int = 160,
    preloadedBitmap: Bitmap? = null,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(song?.id, song?.albumId, preloadedBitmap) {
        mutableStateOf(
            preloadedBitmap ?: song?.let { artworkLoader.getCached(it, decodePx) }
        )
    }

    LaunchedEffect(song?.id, song?.albumId, preloadedBitmap) {
        if (preloadedBitmap != null) {
            bitmap = preloadedBitmap
            return@LaunchedEffect
        }
        if (song == null) {
            bitmap = null
            return@LaunchedEffect
        }
        if (bitmap == null) {
            bitmap = artworkLoader.loadArtwork(song, decodePx)
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(theme.bgSubtle)
            .border(0.75.dp, theme.hairline, shape),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = song?.cleanAlbum,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = theme.textSubtle,
                modifier = Modifier.size((size * 0.42f).coerceIn(18.dp, 64.dp))
            )
        }
    }
}

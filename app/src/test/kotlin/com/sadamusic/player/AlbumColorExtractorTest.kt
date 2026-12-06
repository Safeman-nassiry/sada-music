package com.sadamusic.player

import com.sadamusic.player.ui.theme.AlbumColorExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumColorExtractorTest {

    @Test
    fun extractsVibrantRedPaletteFromCrimsonCover() {
        val crimson = 0xFFD61A24.toInt()
        val deepBlue = 0xFF1A3A99.toInt()
        val pixels = IntArray(1024) { idx -> if (idx < 700) crimson else deepBlue }

        val palette = AlbumColorExtractor.extractFromArgbPixels(pixels)
        assertFalse(palette.isMonochrome)

        val primaryHsl = AlbumColorExtractor.argbToHsl(palette.primaryArgb)
        // Red hue sits near 0 / 360 degrees
        assertTrue("Expected red hue, got ${primaryHsl[0]}", primaryHsl[0] < 25f || primaryHsl[0] > 335f)

        val darkTheme = AlbumColorExtractor.toStudioTheme(palette, isDark = true, isLiving = true)
        assertTrue(darkTheme.isDark)
        assertTrue(darkTheme.isFromArtwork)
        assertEquals(3, darkTheme.orbs.size)

        val lightTheme = AlbumColorExtractor.toStudioTheme(palette, isDark = false, isLiving = false)
        assertFalse(lightTheme.isDark)
        assertFalse(lightTheme.isLiving)
        assertTrue(lightTheme.isFromArtwork)
    }

    @Test
    fun handlesMonochromeArtworkGracefully() {
        val pixels = IntArray(256) { idx ->
            val v = (idx % 255)
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        val palette = AlbumColorExtractor.extractFromArgbPixels(pixels)
        assertTrue(palette.isMonochrome)

        val theme = AlbumColorExtractor.toStudioTheme(palette, isDark = true, isLiving = true)
        assertEquals(3, theme.orbs.size)
    }
}

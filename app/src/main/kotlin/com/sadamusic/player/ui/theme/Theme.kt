package com.sadamusic.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

@Composable
fun SadaTheme(
    studioTheme: StudioThemeSpec,
    content: @Composable () -> Unit
) {
    val colorScheme = if (studioTheme.isDark) {
        darkColorScheme(
            primary = studioTheme.accent,
            onPrimary = studioTheme.accentFg,
            background = studioTheme.bg,
            onBackground = studioTheme.text,
            surface = studioTheme.bg,
            onSurface = studioTheme.text,
            surfaceVariant = studioTheme.bgSubtle,
            onSurfaceVariant = studioTheme.textMuted,
            outline = studioTheme.hairline
        )
    } else {
        lightColorScheme(
            primary = studioTheme.accent,
            onPrimary = studioTheme.accentFg,
            background = studioTheme.bg,
            onBackground = studioTheme.text,
            surface = studioTheme.bg,
            onSurface = studioTheme.text,
            surfaceVariant = studioTheme.bgSubtle,
            onSurfaceVariant = studioTheme.textMuted,
            outline = studioTheme.hairline
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content
    )
}

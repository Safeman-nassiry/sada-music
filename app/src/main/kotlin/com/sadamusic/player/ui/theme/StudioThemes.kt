package com.sadamusic.player.ui.theme

import androidx.compose.ui.graphics.Color

data class AuroraOrbSpec(
    val color: Color,
    val alpha: Float,
    val x: Float,
    val y: Float,
    val radius: Float,
    val ampX: Float,
    val ampY: Float,
    val speedX: Float,
    val speedY: Float,
    val phase: Float
)

data class StudioThemeSpec(
    val id: String,
    val name: String,
    val isLiving: Boolean,
    val isDark: Boolean,
    val bg: Color,
    val bgSubtle: Color,
    val hairline: Color,
    val text: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val accent: Color,
    val accentFg: Color,
    val activeDot: Color,
    val heart: Color,
    val swatchColors: List<Color>,
    val orbs: List<AuroraOrbSpec> = emptyList(),
    val isFromArtwork: Boolean = false
)

object StudioThemes {
    val all: List<StudioThemeSpec> = listOf(
        // ─── Living 30 FPS Studio Themes ─────────────────────────────────────
        StudioThemeSpec(
            id = "daylight",
            name = "Daylight Mist",
            isLiving = true,
            isDark = false,
            bg = Color(0xFFFFFFFF),
            bgSubtle = Color(0x0C0F0F10),
            hairline = Color(0x140F0F10),
            text = Color(0xFF0F0F10),
            textMuted = Color(0xFF64646C),
            textSubtle = Color(0xFFA4A4AE),
            accent = Color(0xFF0F0F10),
            accentFg = Color(0xFFFFFFFF),
            activeDot = Color(0xFF16A34A),
            heart = Color(0xFFFF3040),
            swatchColors = listOf(Color(0xFFFDE3D1), Color(0xFFDCE8FF), Color(0xFF9EBFFF)),
            orbs = listOf(
                AuroraOrbSpec(Color(0xFF7EBAFF), 0.56f, 0.42f, 0.84f, 0.68f, 0.34f, 0.18f, 0.66f, 0.52f, 0.2f),
                AuroraOrbSpec(Color(0xFFD09EFF), 0.50f, 0.58f, 0.80f, 0.66f, 0.32f, 0.20f, 0.54f, 0.72f, 2.4f),
                AuroraOrbSpec(Color(0xFFFFBCA2), 0.44f, 0.50f, 0.22f, 0.54f, 0.36f, 0.16f, 0.82f, 0.58f, 4.4f)
            )
        ),
        StudioThemeSpec(
            id = "electric-blue",
            name = "Electric Blue",
            isLiving = true,
            isDark = true,
            bg = Color(0xFF040B1C),
            bgSubtle = Color(0x12FFFFFF),
            hairline = Color(0x20FFFFFF),
            text = Color(0xFFFFFFFF),
            textMuted = Color(0xC2D6E8FF),
            textSubtle = Color(0x78A8CCFF),
            accent = Color(0xFFFFFFFF),
            accentFg = Color(0xFF050E24),
            activeDot = Color(0xFF4ADE80),
            heart = Color(0xFFFF4D6D),
            swatchColors = listOf(Color(0xFF040B1C), Color(0xFF0E3C9E), Color(0xFF38BDF8)),
            orbs = listOf(
                AuroraOrbSpec(Color(0xFF1D63ED), 0.90f, 0.44f, 0.82f, 0.66f, 0.36f, 0.18f, 0.70f, 0.54f, 0.0f),
                AuroraOrbSpec(Color(0xFF0B2A6F), 0.86f, 0.58f, 0.72f, 0.68f, 0.34f, 0.20f, 0.56f, 0.74f, 2.1f),
                AuroraOrbSpec(Color(0xFF38BDF8), 0.52f, 0.50f, 0.90f, 0.46f, 0.38f, 0.16f, 0.88f, 0.60f, 4.2f)
            )
        ),
        StudioThemeSpec(
            id = "crimson",
            name = "Crimson Velvet",
            isLiving = true,
            isDark = true,
            bg = Color(0xFF050507),
            bgSubtle = Color(0x10FFFFFF),
            hairline = Color(0x1DFFFFFF),
            text = Color(0xFFFFFFFF),
            textMuted = Color(0xB8FFE8E8),
            textSubtle = Color(0x70FFD2D2),
            accent = Color(0xFFFFFFFF),
            accentFg = Color(0xFF090607),
            activeDot = Color(0xFF4ADE80),
            heart = Color(0xFFFF453A),
            swatchColors = listOf(Color(0xFF050608), Color(0xFF63080D), Color(0xFFC91316)),
            orbs = listOf(
                AuroraOrbSpec(Color(0xFFD61216), 0.90f, 0.42f, 0.84f, 0.64f, 0.36f, 0.18f, 0.72f, 0.54f, 0.0f),
                AuroraOrbSpec(Color(0xFF800616), 0.84f, 0.58f, 0.78f, 0.66f, 0.34f, 0.20f, 0.58f, 0.76f, 2.2f),
                AuroraOrbSpec(Color(0xFFFF482A), 0.48f, 0.50f, 0.90f, 0.46f, 0.38f, 0.16f, 0.90f, 0.62f, 4.1f)
            )
        ),
        StudioThemeSpec(
            id = "ultraviolet",
            name = "Ultraviolet Haze",
            isLiving = true,
            isDark = true,
            bg = Color(0xFF05040A),
            bgSubtle = Color(0x10FFFFFF),
            hairline = Color(0x1DFFFFFF),
            text = Color(0xFFFFFFFF),
            textMuted = Color(0xBDEDE6FF),
            textSubtle = Color(0x73D2C6FF),
            accent = Color(0xFFFFFFFF),
            accentFg = Color(0xFF0B0714),
            activeDot = Color(0xFF5EEAD4),
            heart = Color(0xFFFF4D8D),
            swatchColors = listOf(Color(0xFF05040A), Color(0xFF3E18A8), Color(0xFF9F6BFF)),
            orbs = listOf(
                AuroraOrbSpec(Color(0xFF7B3EF8), 0.88f, 0.54f, 0.86f, 0.64f, 0.36f, 0.18f, 0.68f, 0.56f, 0.4f),
                AuroraOrbSpec(Color(0xFF4214B8), 0.84f, 0.42f, 0.78f, 0.66f, 0.34f, 0.20f, 0.56f, 0.74f, 2.5f),
                AuroraOrbSpec(Color(0xFFC084FC), 0.48f, 0.50f, 0.92f, 0.44f, 0.38f, 0.15f, 0.88f, 0.60f, 4.5f)
            )
        ),
        StudioThemeSpec(
            id = "ocean",
            name = "Midnight Ocean",
            isLiving = true,
            isDark = true,
            bg = Color(0xFF030710),
            bgSubtle = Color(0x10FFFFFF),
            hairline = Color(0x1DFFFFFF),
            text = Color(0xFFFFFFFF),
            textMuted = Color(0xBDD8EEFF),
            textSubtle = Color(0x70B0DCFF),
            accent = Color(0xFFFFFFFF),
            accentFg = Color(0xFF040C1C),
            activeDot = Color(0xFF34D399),
            heart = Color(0xFFFF4D6D),
            swatchColors = listOf(Color(0xFF030710), Color(0xFF093A78), Color(0xFF1EA7FD)),
            orbs = listOf(
                AuroraOrbSpec(Color(0xFF147CFF), 0.86f, 0.46f, 0.84f, 0.64f, 0.36f, 0.18f, 0.66f, 0.52f, 0.8f),
                AuroraOrbSpec(Color(0xFF063274), 0.86f, 0.58f, 0.78f, 0.66f, 0.34f, 0.20f, 0.54f, 0.72f, 2.9f),
                AuroraOrbSpec(Color(0xFF22D3EE), 0.46f, 0.50f, 0.92f, 0.44f, 0.38f, 0.15f, 0.86f, 0.58f, 4.8f)
            )
        ),
        StudioThemeSpec(
            id = "emerald",
            name = "Emerald Aurora",
            isLiving = true,
            isDark = true,
            bg = Color(0xFF030806),
            bgSubtle = Color(0x10FFFFFF),
            hairline = Color(0x1DFFFFFF),
            text = Color(0xFFFFFFFF),
            textMuted = Color(0xBDD4FAEC),
            textSubtle = Color(0x70A8E8D2),
            accent = Color(0xFFFFFFFF),
            accentFg = Color(0xFF04140E),
            activeDot = Color(0xFF4ADE80),
            heart = Color(0xFFFF4D6D),
            swatchColors = listOf(Color(0xFF030806), Color(0xFF0A664D), Color(0xFF20CE90)),
            orbs = listOf(
                AuroraOrbSpec(Color(0xFF18CE90), 0.84f, 0.45f, 0.86f, 0.64f, 0.36f, 0.18f, 0.68f, 0.54f, 0.3f),
                AuroraOrbSpec(Color(0xFF0A6C52), 0.86f, 0.58f, 0.78f, 0.66f, 0.34f, 0.20f, 0.56f, 0.74f, 2.6f),
                AuroraOrbSpec(Color(0xFF5EEAD4), 0.44f, 0.50f, 0.92f, 0.44f, 0.38f, 0.15f, 0.86f, 0.60f, 4.6f)
            )
        ),
        StudioThemeSpec(
            id = "amber",
            name = "Sunset Amber",
            isLiving = true,
            isDark = true,
            bg = Color(0xFF080504),
            bgSubtle = Color(0x10FFFFFF),
            hairline = Color(0x1DFFFFFF),
            text = Color(0xFFFFFFFF),
            textMuted = Color(0xBDFFEAD6),
            textSubtle = Color(0x70FFD4B4),
            accent = Color(0xFFFFFFFF),
            accentFg = Color(0xFF160B05),
            activeDot = Color(0xFF34D399),
            heart = Color(0xFFFF5A5F),
            swatchColors = listOf(Color(0xFF070504), Color(0xFF9E380B), Color(0xFFFF8B2E)),
            orbs = listOf(
                AuroraOrbSpec(Color(0xFFF87218), 0.88f, 0.44f, 0.86f, 0.64f, 0.36f, 0.18f, 0.70f, 0.54f, 1.0f),
                AuroraOrbSpec(Color(0xFFB0280C), 0.84f, 0.58f, 0.80f, 0.66f, 0.34f, 0.20f, 0.56f, 0.72f, 3.1f),
                AuroraOrbSpec(Color(0xFFFFBE4A), 0.48f, 0.50f, 0.92f, 0.44f, 0.38f, 0.15f, 0.88f, 0.62f, 5.0f)
            )
        ),
        StudioThemeSpec(
            id = "rose",
            name = "Velvet Rose",
            isLiving = true,
            isDark = true,
            bg = Color(0xFF070407),
            bgSubtle = Color(0x10FFFFFF),
            hairline = Color(0x1DFFFFFF),
            text = Color(0xFFFFFFFF),
            textMuted = Color(0xBDFFE0EE),
            textSubtle = Color(0x75FFC6E0),
            accent = Color(0xFFFFFFFF),
            accentFg = Color(0xFF170710),
            activeDot = Color(0xFF5EEAD4),
            heart = Color(0xFFFF4D79),
            swatchColors = listOf(Color(0xFF060406), Color(0xFF8C1450), Color(0xFFF2559B)),
            orbs = listOf(
                AuroraOrbSpec(Color(0xFFEC3E8E), 0.88f, 0.54f, 0.86f, 0.64f, 0.36f, 0.18f, 0.70f, 0.55f, 0.6f),
                AuroraOrbSpec(Color(0xFF8A105C), 0.86f, 0.42f, 0.80f, 0.66f, 0.34f, 0.20f, 0.58f, 0.74f, 2.8f),
                AuroraOrbSpec(Color(0xFFFF8EC6), 0.48f, 0.50f, 0.92f, 0.44f, 0.38f, 0.15f, 0.88f, 0.60f, 4.7f)
            )
        ),

        // ─── Minimal Clean Static Solids ─────────────────────────────────────
        StudioThemeSpec(
            id = "swiss",
            name = "Pure White",
            isLiving = false,
            isDark = false,
            bg = Color(0xFFFFFFFF),
            bgSubtle = Color(0xFFF5F5F7),
            hairline = Color(0xFFECECEF),
            text = Color(0xFF0F0F10),
            textMuted = Color(0xFF76767C),
            textSubtle = Color(0xFFB4B4BA),
            accent = Color(0xFF0F0F10),
            accentFg = Color(0xFFFFFFFF),
            activeDot = Color(0xFF16A34A),
            heart = Color(0xFFFF3040),
            swatchColors = listOf(Color(0xFFFFFFFF), Color(0xFFF2F2F5))
        ),
        StudioThemeSpec(
            id = "concrete",
            name = "Warm Paper",
            isLiving = false,
            isDark = false,
            bg = Color(0xFFFAF9F6),
            bgSubtle = Color(0xFFF0EDE7),
            hairline = Color(0xFFE8E4DC),
            text = Color(0xFF161513),
            textMuted = Color(0xFF7A756C),
            textSubtle = Color(0xFFB8B2A8),
            accent = Color(0xFF161513),
            accentFg = Color(0xFFFAF9F6),
            activeDot = Color(0xFF15803D),
            heart = Color(0xFFE11D48),
            swatchColors = listOf(Color(0xFFFAF9F6), Color(0xFFEAE5DC))
        ),
        StudioThemeSpec(
            id = "obsidian",
            name = "Pure Black",
            isLiving = false,
            isDark = true,
            bg = Color(0xFF08080A),
            bgSubtle = Color(0xFF151518),
            hairline = Color(0x17FFFFFF),
            text = Color(0xFFF7F7F8),
            textMuted = Color(0xFF8E8E95),
            textSubtle = Color(0xFF585860),
            accent = Color(0xFFFFFFFF),
            accentFg = Color(0xFF08080A),
            activeDot = Color(0xFF30D158),
            heart = Color(0xFFFF375F),
            swatchColors = listOf(Color(0xFF18181B), Color(0xFF050506))
        )
    )

    val living: List<StudioThemeSpec> = all.filter { it.isLiving }
    val minimal: List<StudioThemeSpec> = all.filter { !it.isLiving }
    val widgetThemes: List<StudioThemeSpec> = listOf(
        byId("electric-blue"),
        byId("daylight"),
        byId("crimson"),
        byId("ultraviolet"),
        byId("emerald"),
        byId("swiss"),
        byId("obsidian")
    )

    fun byId(id: String?): StudioThemeSpec =
        all.firstOrNull { it.id == id } ?: all.first()
}

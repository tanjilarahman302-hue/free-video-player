package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class GlassThemePreset(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewBase: Color
) {
    ROSE_GLASS(
        id = "rose_glass",
        displayName = "Rose Glass",
        subtitle = "Burgundy, crimson & rose",
        previewPrimary = Color(0xFFFF4D88),
        previewSecondary = Color(0xFF9E1946),
        previewBase = Color(0xFF1D040D)
    ),
    OCEAN_GLASS(
        id = "ocean_glass",
        displayName = "Ocean Glass",
        subtitle = "Cyan, aqua & deep sea",
        previewPrimary = Color(0xFF22D3EE),
        previewSecondary = Color(0xFF0284C7),
        previewBase = Color(0xFF041322)
    ),
    VIOLET_GLASS(
        id = "violet_glass",
        displayName = "Violet Glass",
        subtitle = "Lavender, amethyst & indigo",
        previewPrimary = Color(0xFFC084FC),
        previewSecondary = Color(0xFF6366F1),
        previewBase = Color(0xFF120824)
    ),
    EMERALD_GLASS(
        id = "emerald_glass",
        displayName = "Emerald Glass",
        subtitle = "Mint, jade & deep forest",
        previewPrimary = Color(0xFF34D399),
        previewSecondary = Color(0xFF059669),
        previewBase = Color(0xFF031912)
    ),
    MIDNIGHT_GLASS(
        id = "midnight_glass",
        displayName = "Midnight Glass",
        subtitle = "Obsidian, silver & ice blue",
        previewPrimary = Color(0xFF60A5FA),
        previewSecondary = Color(0xFF94A3B8),
        previewBase = Color(0xFF070A10)
    );

    companion object {
        fun fromId(id: String): GlassThemePreset =
            entries.firstOrNull { it.id == id } ?: ROSE_GLASS
    }
}

@Immutable
data class ThemeConfig(
    val preset: GlassThemePreset = GlassThemePreset.ROSE_GLASS,
    val isDarkMode: Boolean = true,
    val glassIntensity: Float = 0.72f,
    val blurRadiusDp: Float = 20f,
    val transparency: Float = 0.24f,
    val customAccentArgb: Long? = null
)

@Immutable
data class GlassPalette(
    val backgroundTop: Color,
    val backgroundMid: Color,
    val backgroundBottom: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassBorderStart: Color,
    val glassBorderEnd: Color,
    val specularHighlight: Color,
    val accent: Color,
    val accentSoft: Color,
    val secondaryAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val shadowColor: Color,
    val isDark: Boolean
)

package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

object GlassColors {
    val PresetAccents = listOf(
        Color(0xFFFF4D88), // Rose Pink
        Color(0xFFE11D48), // Crimson Red
        Color(0xFF22D3EE), // Aqua Cyan
        Color(0xFF60A5FA), // Cool Ice Blue
        Color(0xFFC084FC), // Lavender Violet
        Color(0xFF34D399), // Mint Emerald
        Color(0xFFF59E0B), // Amber Gold
        Color(0xFFE2E8F0)  // Frosted Silver
    )

    fun buildPalette(config: ThemeConfig): GlassPalette {
        val base = when (config.preset) {
            GlassThemePreset.ROSE_GLASS -> if (config.isDarkMode) {
                BasePalette(
                    bgTop = Color(0xFF1A040C),
                    bgMid = Color(0xFF310817),
                    bgBottom = Color(0xFF100308),
                    orb1 = Color(0xFFFF3D7F),
                    orb2 = Color(0xFF9F1239),
                    orb3 = Color(0xFFFB7185),
                    accent = Color(0xFFFF5C93),
                    secondary = Color(0xFFF43F5E)
                )
            } else {
                BasePalette(
                    bgTop = Color(0xFFFFF1F5),
                    bgMid = Color(0xFFFCE7F3),
                    bgBottom = Color(0xFFFDF2F8),
                    orb1 = Color(0xFFFF85B3),
                    orb2 = Color(0xFFFDA4AF),
                    orb3 = Color(0xFFE11D48),
                    accent = Color(0xFFBE185D),
                    secondary = Color(0xFF9F1239)
                )
            }

            GlassThemePreset.OCEAN_GLASS -> if (config.isDarkMode) {
                BasePalette(
                    bgTop = Color(0xFF03101C),
                    bgMid = Color(0xFF08243E),
                    bgBottom = Color(0xFF020B14),
                    orb1 = Color(0xFF06B6D4),
                    orb2 = Color(0xFF0284C7),
                    orb3 = Color(0xFF67E8F9),
                    accent = Color(0xFF22D3EE),
                    secondary = Color(0xFF38BDF8)
                )
            } else {
                BasePalette(
                    bgTop = Color(0xFFECFEFF),
                    bgMid = Color(0xFFE0F2FE),
                    bgBottom = Color(0xFFF0F9FF),
                    orb1 = Color(0xFF67E8F9),
                    orb2 = Color(0xFF7DD3FC),
                    orb3 = Color(0xFF0284C7),
                    accent = Color(0xFF0284C7),
                    secondary = Color(0xFF0891B2)
                )
            }

            GlassThemePreset.VIOLET_GLASS -> if (config.isDarkMode) {
                BasePalette(
                    bgTop = Color(0xFF0E061E),
                    bgMid = Color(0xFF200E3F),
                    bgBottom = Color(0xFF090414),
                    orb1 = Color(0xFFA855F7),
                    orb2 = Color(0xFF4F46E5),
                    orb3 = Color(0xFFE879F9),
                    accent = Color(0xFFC084FC),
                    secondary = Color(0xFF818CF8)
                )
            } else {
                BasePalette(
                    bgTop = Color(0xFFFAF5FF),
                    bgMid = Color(0xFFF3E8FF),
                    bgBottom = Color(0xFFEEF2FF),
                    orb1 = Color(0xFFD8B4FE),
                    orb2 = Color(0xFFA5B4FC),
                    orb3 = Color(0xFF7C3AED),
                    accent = Color(0xFF7C3AED),
                    secondary = Color(0xFF4F46E5)
                )
            }

            GlassThemePreset.EMERALD_GLASS -> if (config.isDarkMode) {
                BasePalette(
                    bgTop = Color(0xFF03150F),
                    bgMid = Color(0xFF072B1F),
                    bgBottom = Color(0xFF020D09),
                    orb1 = Color(0xFF10B981),
                    orb2 = Color(0xFF047857),
                    orb3 = Color(0xFF6EE7B7),
                    accent = Color(0xFF34D399),
                    secondary = Color(0xFF6EE7B7)
                )
            } else {
                BasePalette(
                    bgTop = Color(0xFFECFDF5),
                    bgMid = Color(0xFFD1FAE5),
                    bgBottom = Color(0xFFF0FDFA),
                    orb1 = Color(0xFF6EE7B7),
                    orb2 = Color(0xFF5EEAD4),
                    orb3 = Color(0xFF059669),
                    accent = Color(0xFF059669),
                    secondary = Color(0xFF0D9488)
                )
            }

            GlassThemePreset.MIDNIGHT_GLASS -> if (config.isDarkMode) {
                BasePalette(
                    bgTop = Color(0xFF05070B),
                    bgMid = Color(0xFF101827),
                    bgBottom = Color(0xFF030407),
                    orb1 = Color(0xFF3B82F6),
                    orb2 = Color(0xFF64748B),
                    orb3 = Color(0xFF93C5FD),
                    accent = Color(0xFF60A5FA),
                    secondary = Color(0xFFCBD5E1)
                )
            } else {
                BasePalette(
                    bgTop = Color(0xFFF8FAFC),
                    bgMid = Color(0xFFE2E8F0),
                    bgBottom = Color(0xFFF1F5F9),
                    orb1 = Color(0xFF93C5FD),
                    orb2 = Color(0xFFCBD5E1),
                    orb3 = Color(0xFF2563EB),
                    accent = Color(0xFF2563EB),
                    secondary = Color(0xFF475569)
                )
            }
        }

        val resolvedAccent = config.customAccentArgb?.let { Color(it) } ?: base.accent
        val intensity = config.glassIntensity.coerceIn(0.1f, 1f)
        val alphaBase = config.transparency.coerceIn(0.06f, 0.72f)

        val glassTop = if (config.isDarkMode) {
            lerp(Color.White, resolvedAccent, 0.14f * intensity).copy(alpha = (alphaBase + 0.10f * intensity).coerceIn(0.08f, 0.75f))
        } else {
            lerp(Color.White, resolvedAccent, 0.08f * intensity).copy(alpha = (alphaBase + 0.42f).coerceIn(0.45f, 0.88f))
        }

        val glassBottom = if (config.isDarkMode) {
            lerp(Color(0xFF0D0D12), base.bgMid, 0.45f).copy(alpha = (alphaBase + 0.22f).coerceIn(0.18f, 0.85f))
        } else {
            Color.White.copy(alpha = (alphaBase + 0.30f).coerceIn(0.38f, 0.82f))
        }

        val borderStart = if (config.isDarkMode) {
            Color.White.copy(alpha = (0.28f + 0.24f * intensity).coerceIn(0.18f, 0.60f))
        } else {
            Color.White.copy(alpha = 0.92f)
        }

        val borderEnd = if (config.isDarkMode) {
            resolvedAccent.copy(alpha = (0.14f + 0.20f * intensity).coerceIn(0.10f, 0.42f))
        } else {
            resolvedAccent.copy(alpha = 0.25f)
        }

        return GlassPalette(
            backgroundTop = base.bgTop,
            backgroundMid = base.bgMid,
            backgroundBottom = base.bgBottom,
            orbPrimary = base.orb1,
            orbSecondary = base.orb2,
            orbTertiary = base.orb3,
            glassFillTop = glassTop,
            glassFillBottom = glassBottom,
            glassBorderStart = borderStart,
            glassBorderEnd = borderEnd,
            specularHighlight = Color.White.copy(alpha = if (config.isDarkMode) 0.18f * intensity else 0.72f),
            accent = resolvedAccent,
            accentSoft = resolvedAccent.copy(alpha = if (config.isDarkMode) 0.22f else 0.16f),
            secondaryAccent = base.secondary,
            textPrimary = if (config.isDarkMode) Color(0xFFFDF8FA) else Color(0xFF141118),
            textSecondary = if (config.isDarkMode) Color(0xFFD6C8D0) else Color(0xFF474151),
            textMuted = if (config.isDarkMode) Color(0xFF9C8A94) else Color(0xFF6B7280),
            shadowColor = if (config.isDarkMode) Color.Black.copy(alpha = 0.45f) else resolvedAccent.copy(alpha = 0.16f),
            isDark = config.isDarkMode
        )
    }

    private data class BasePalette(
        val bgTop: Color,
        val bgMid: Color,
        val bgBottom: Color,
        val orb1: Color,
        val orb2: Color,
        val orb3: Color,
        val accent: Color,
        val secondary: Color
    )
}

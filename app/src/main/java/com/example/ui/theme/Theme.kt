package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalGlassPalette = staticCompositionLocalOf {
    GlassColors.buildPalette(ThemeConfig())
}

val LocalThemeConfig = staticCompositionLocalOf {
    ThemeConfig()
}

@Composable
fun FreeVideoTheme(
    themeConfig: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit
) {
    val palette = GlassColors.buildPalette(themeConfig)
    val colorScheme = if (themeConfig.isDarkMode) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            secondary = palette.secondaryAccent,
            onSecondary = Color.White,
            tertiary = palette.orbTertiary,
            background = palette.backgroundTop,
            onBackground = palette.textPrimary,
            surface = palette.backgroundMid,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.glassFillBottom,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.glassBorderStart,
            error = Color(0xFFFF6B6B)
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            secondary = palette.secondaryAccent,
            onSecondary = Color.White,
            tertiary = palette.orbTertiary,
            background = palette.backgroundTop,
            onBackground = palette.textPrimary,
            surface = palette.glassFillTop,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.glassFillBottom,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.glassBorderEnd,
            error = Color(0xFFDC2626)
        )
    }

    CompositionLocalProvider(
        LocalGlassPalette provides palette,
        LocalThemeConfig provides themeConfig
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FreeVideoTypography,
            content = content
        )
    }
}

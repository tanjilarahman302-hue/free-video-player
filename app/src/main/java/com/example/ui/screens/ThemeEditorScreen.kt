package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FreeVideoTheme
import com.example.ui.theme.GlassColors
import com.example.ui.theme.GlassThemePreset
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LiquidGlassIconButton
import com.example.ui.theme.LiquidGlassSurface
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.ThemeConfig
import kotlin.math.roundToInt

@Composable
fun ThemeEditorScreen(
    currentConfig: ThemeConfig,
    onSaveTheme: (ThemeConfig) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var draft by remember(currentConfig) { mutableStateOf(currentConfig) }

    // Wrap the Theme Editor in a live preview of `draft` so users preview every change instantaneously!
    FreeVideoTheme(themeConfig = draft) {
        val palette = LocalGlassPalette.current
        LiquidGlassBackdrop(modifier = modifier) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LiquidGlassIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                onClick = onBack
                            )
                            Spacer(Modifier.width(12.dp))
                            Text("Theme Editor", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
                        }
                        TextButton(onClick = { draft = ThemeConfig() }) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset", color = palette.accent)
                        }
                    }
                }

                // Live Preview Card
                item {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(26.dp),
                        elevation = 14.dp,
                        highlightAccent = true
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("LIVE GLASS PREVIEW", style = MaterialTheme.typography.labelSmall, color = palette.accent)
                                Spacer(Modifier.height(4.dp))
                                Text(draft.preset.displayName, style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                                Text(
                                    "${if (draft.isDarkMode) "Dark" else "Light"} • Blur ${draft.blurRadiusDp.roundToInt()}dp • Glass ${(draft.glassIntensity * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                            }
                        }
                    }
                }

                // 5 Color Theme Presets
                item {
                    Text(
                        "Liquid Glass Themes",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(GlassThemePreset.entries) { preset ->
                            val selected = draft.preset == preset
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .width(136.dp)
                                    .testTag("theme_preset_${preset.id}"),
                                shape = RoundedCornerShape(20.dp),
                                highlightAccent = selected,
                                onClick = { draft = draft.copy(preset = preset, customAccentArgb = null) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(preset.previewBase, preset.previewSecondary, preset.previewPrimary)
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Color.White)
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(preset.displayName, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                    Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Light / Dark Mode + Sliders
                item {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(
                                        if (draft.isDarkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                        contentDescription = null,
                                        tint = palette.accent
                                    )
                                    Text(
                                        if (draft.isDarkMode) "Dark Glass Appearance" else "Light Glass Appearance",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary
                                    )
                                }
                                Switch(
                                    checked = draft.isDarkMode,
                                    onCheckedChange = { draft = draft.copy(isDarkMode = it) },
                                    modifier = Modifier.testTag("theme_dark_switch")
                                )
                            }

                            SliderLabeled(
                                label = "Glass Intensity",
                                valueLabel = "${(draft.glassIntensity * 100).roundToInt()}%",
                                value = draft.glassIntensity,
                                range = 0.2f..1.0f,
                                onValueChange = { draft = draft.copy(glassIntensity = it) }
                            )

                            SliderLabeled(
                                label = "Background Blur",
                                valueLabel = "${draft.blurRadiusDp.roundToInt()} dp",
                                value = draft.blurRadiusDp,
                                range = 0f..32f,
                                onValueChange = { draft = draft.copy(blurRadiusDp = it) }
                            )

                            SliderLabeled(
                                label = "Surface Transparency",
                                valueLabel = "${(draft.transparency * 100).roundToInt()}%",
                                value = draft.transparency,
                                range = 0.08f..0.65f,
                                onValueChange = { draft = draft.copy(transparency = it) }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Accent Color", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                if (draft.customAccentArgb != null) {
                                    TextButton(onClick = { draft = draft.copy(customAccentArgb = null) }) {
                                        Text("Use Theme Default", color = palette.accent)
                                    }
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(GlassColors.PresetAccents) { color ->
                                    val argb = color.toArgb().toLong() and 0xFFFFFFFFL
                                    val isChosen = draft.customAccentArgb == argb
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .border(
                                                width = if (isChosen) 2.5.dp else 1.dp,
                                                color = if (isChosen) Color.White else Color.White.copy(alpha = 0.35f),
                                                shape = CircleShape
                                            )
                                            .clickable { draft = draft.copy(customAccentArgb = argb) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isChosen) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Save Button
                item {
                    Button(
                        onClick = {
                            onSaveTheme(draft)
                            onBack()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(54.dp)
                            .testTag("theme_save_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("Save Preferred Theme", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderLabeled(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalGlassPalette.current
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = palette.accent)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.glassBorderStart.copy(alpha = 0.25f)
            )
        )
    }
}

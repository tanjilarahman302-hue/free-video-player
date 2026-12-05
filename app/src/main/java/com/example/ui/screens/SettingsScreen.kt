package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AspectRatioMode
import com.example.data.model.StorageOverview
import com.example.data.preferences.AppPreferences
import com.example.ui.theme.GlassThemePreset
import com.example.ui.theme.LiquidGlassPill
import com.example.ui.theme.LiquidGlassSurface
import com.example.ui.theme.LocalGlassPalette
import com.example.ui.theme.ThemeConfig
import com.example.util.Formatters

@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    storageOverview: StorageOverview,
    lockedVideoCount: Int,
    biometricAvailable: Boolean,
    onQuickSelectTheme: (GlassThemePreset) -> Unit,
    onOpenThemeEditor: () -> Unit,
    onUpdatePlayerSettings: (Float, AspectRatioMode, Boolean, Boolean, Boolean, Int) -> Unit,
    onUpdateGestureSettings: (Boolean, Boolean, Boolean) -> Unit,
    onUpdateSubtitleEnabled: (Boolean) -> Unit,
    onChangeLanguage: (String) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onOpenVault: () -> Unit,
    onConfigureVaultPin: () -> Unit,
    onClearHistory: () -> Unit,
    onClearCache: () -> Unit,
    onOpenEqualizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.nav_settings),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary
            )
        }

        // Appearance & 5 Themes
        item {
            SettingsGlassGroup(title = stringResource(R.string.appearance), icon = Icons.Rounded.Palette) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(GlassThemePreset.entries) { preset ->
                        val selected = preferences.themeConfig.preset == preset
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onQuickSelectTheme(preset) }
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(listOf(preset.previewBase, preset.previewPrimary))
                                    )
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                preset.displayName.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) palette.accent else palette.textSecondary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingsActionRow(
                    title = stringResource(R.string.theme_editor),
                    subtitle = "Customize blur, glass intensity, transparency & accent",
                    onClick = onOpenThemeEditor,
                    modifier = Modifier.testTag("settings_theme_editor_button")
                )
            }
        }

        // Player & Playback Settings
        item {
            SettingsGlassGroup(title = stringResource(R.string.player_settings), icon = Icons.Rounded.PlayCircle) {
                SettingsSwitchRow(
                    title = "Resume Last Position",
                    subtitle = "Continue local videos from where you left off",
                    checked = preferences.resumePlayback,
                    onCheckedChange = {
                        onUpdatePlayerSettings(
                            preferences.playbackSpeed,
                            preferences.aspectRatioMode,
                            it,
                            preferences.backgroundAudioForVideo,
                            preferences.autoEnterPip,
                            preferences.seekStepSeconds
                        )
                    }
                )
                SettingsSwitchRow(
                    title = "Background Audio Playback",
                    subtitle = "Keep audio playing when leaving video screen",
                    checked = preferences.backgroundAudioForVideo,
                    onCheckedChange = {
                        onUpdatePlayerSettings(
                            preferences.playbackSpeed,
                            preferences.aspectRatioMode,
                            preferences.resumePlayback,
                            it,
                            preferences.autoEnterPip,
                            preferences.seekStepSeconds
                        )
                    }
                )
                SettingsSwitchRow(
                    title = "Auto Picture-in-Picture",
                    subtitle = "Enter floating PiP window on home gesture",
                    checked = preferences.autoEnterPip,
                    onCheckedChange = {
                        onUpdatePlayerSettings(
                            preferences.playbackSpeed,
                            preferences.aspectRatioMode,
                            preferences.resumePlayback,
                            preferences.backgroundAudioForVideo,
                            it,
                            preferences.seekStepSeconds
                        )
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Default Aspect", style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(AspectRatioMode.entries) { mode ->
                            LiquidGlassPill(
                                text = mode.label,
                                selected = preferences.aspectRatioMode == mode,
                                onClick = {
                                    onUpdatePlayerSettings(
                                        preferences.playbackSpeed,
                                        mode,
                                        preferences.resumePlayback,
                                        preferences.backgroundAudioForVideo,
                                        preferences.autoEnterPip,
                                        preferences.seekStepSeconds
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // Audio & Subtitle Settings
        item {
            SettingsGlassGroup(title = stringResource(R.string.audio_settings), icon = Icons.Rounded.GraphicEq) {
                SettingsActionRow(
                    title = stringResource(R.string.equalizer),
                    subtitle = if (preferences.equalizerEnabled) "Active • Preset #${preferences.equalizerPresetIndex + 1}" else "Configure hardware audio bands",
                    onClick = onOpenEqualizer
                )
            }
        }

        item {
            SettingsGlassGroup(title = stringResource(R.string.subtitle_settings), icon = Icons.Rounded.ClosedCaption) {
                SettingsSwitchRow(
                    title = "Show Subtitles by Default",
                    subtitle = "Auto-display embedded or imported .SRT / .VTT",
                    checked = preferences.subtitlesEnabled,
                    onCheckedChange = onUpdateSubtitleEnabled
                )
            }
        }

        // Gesture Controls
        item {
            SettingsGlassGroup(title = stringResource(R.string.gesture_settings), icon = Icons.Rounded.TouchApp) {
                SettingsSwitchRow(
                    title = "Left-Edge Brightness Swipe",
                    subtitle = "Swipe vertically on left side during playback",
                    checked = preferences.brightnessGestureEnabled,
                    onCheckedChange = {
                        onUpdateGestureSettings(it, preferences.volumeGestureEnabled, preferences.doubleTapSeekEnabled)
                    }
                )
                SettingsSwitchRow(
                    title = "Right-Edge Volume Swipe",
                    subtitle = "Swipe vertically on right side during playback",
                    checked = preferences.volumeGestureEnabled,
                    onCheckedChange = {
                        onUpdateGestureSettings(preferences.brightnessGestureEnabled, it, preferences.doubleTapSeekEnabled)
                    }
                )
                SettingsSwitchRow(
                    title = "Double-Tap Seek (±${preferences.seekStepSeconds}s)",
                    subtitle = "Double tap left or right side to skip",
                    checked = preferences.doubleTapSeekEnabled,
                    onCheckedChange = {
                        onUpdateGestureSettings(preferences.brightnessGestureEnabled, preferences.volumeGestureEnabled, it)
                    }
                )
            }
        }

        // Language Selection (English & Bengali)
        item {
            SettingsGlassGroup(title = stringResource(R.string.language), icon = Icons.Rounded.Language) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LiquidGlassPill(
                        text = "English",
                        selected = preferences.appLanguage == "en",
                        onClick = { onChangeLanguage("en") },
                        modifier = Modifier.testTag("lang_en_button")
                    )
                    LiquidGlassPill(
                        text = "বাংলা (Bengali)",
                        selected = preferences.appLanguage == "bn",
                        onClick = { onChangeLanguage("bn") },
                        modifier = Modifier.testTag("lang_bn_button")
                    )
                }
            }
        }

        // App Lock & Private Videos
        item {
            SettingsGlassGroup(title = "App Lock & Private Videos", icon = Icons.Rounded.Security) {
                SettingsSwitchRow(
                    title = "App Lock",
                    subtitle = if (preferences.appLockEnabled) {
                        "App locks automatically when reopened"
                    } else {
                        "Require PIN or biometric authentication on launch & reopen"
                    },
                    checked = preferences.appLockEnabled,
                    onCheckedChange = onToggleAppLock
                )
                SettingsSwitchRow(
                    title = "Biometric Authentication",
                    subtitle = if (biometricAvailable) {
                        "Allow fingerprint or face unlock alongside your PIN"
                    } else {
                        "No biometric credential enrolled on this device"
                    },
                    checked = preferences.biometricEnabled && biometricAvailable,
                    onCheckedChange = { enabled ->
                        if (biometricAvailable) onToggleBiometric(enabled)
                    }
                )
                SettingsActionRow(
                    title = if (preferences.hasVaultPin) "Change Security PIN" else "Set Security PIN",
                    subtitle = if (preferences.hasVaultPin) {
                        "PIN configured • Tap to change or remove"
                    } else {
                        "Create a 4–6 digit PIN for App Lock & Private Vault"
                    },
                    onClick = onConfigureVaultPin,
                    modifier = Modifier.testTag("settings_pin_button")
                )
                SettingsActionRow(
                    title = "Private Videos Vault",
                    subtitle = if (lockedVideoCount > 0) {
                        "$lockedVideoCount encrypted item(s) • Android Keystore AES-256-GCM"
                    } else {
                        "Android Keystore AES-256-GCM encrypted video vault"
                    },
                    onClick = onOpenVault,
                    modifier = Modifier.testTag("settings_private_vault_button")
                )
                SettingsActionRow(
                    title = stringResource(R.string.clear_history),
                    subtitle = "Remove watch history & resume markers",
                    onClick = onClearHistory
                )
            }
        }

        // Storage & Cache Management
        item {
            SettingsGlassGroup(title = stringResource(R.string.storage_management), icon = Icons.Rounded.CleaningServices) {
                StorageInfoGlassCard(overview = storageOverview)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Cache: ${Formatters.formatFileSize(storageOverview.cacheBytes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                    TextButton(onClick = onClearCache) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.clear_cache), color = palette.accent)
                    }
                }
            }
        }

        // About & Architecture Info
        item {
            SettingsGlassGroup(title = stringResource(R.string.about_app), icon = Icons.Rounded.Info) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LiquidGlassSurface(
                        modifier = Modifier.size(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        elevation = 8.dp,
                        highlightAccent = true
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.free_video_icon),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "FREE VIDEO PLAYER • v1.0.0",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Powered by AndroidX Media3 ExoPlayer, MediaSession, Room, and Android Keystore encryption. Network streaming supports HTTP & HTTPS; modular NetworkMediaSourceProvider architecture ready for future SMB/DLNA plugins.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun SettingsGlassGroup(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    val palette = LocalGlassPalette.current
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        elevation = 6.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = palette.textMuted)
    }
}

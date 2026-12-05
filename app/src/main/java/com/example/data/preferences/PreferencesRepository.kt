package com.example.data.preferences

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AspectRatioMode
import com.example.data.model.LayoutMode
import com.example.data.model.SortField
import com.example.data.model.SortOrder
import com.example.ui.theme.GlassThemePreset
import com.example.ui.theme.ThemeConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "free_video_prefs")

@Immutable
data class AppPreferences(
    val themeConfig: ThemeConfig = ThemeConfig(),
    val playbackSpeed: Float = 1.0f,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val resumePlayback: Boolean = true,
    val backgroundAudioForVideo: Boolean = true,
    val autoEnterPip: Boolean = true,
    val seekStepSeconds: Int = 10,
    val brightnessGestureEnabled: Boolean = true,
    val volumeGestureEnabled: Boolean = true,
    val doubleTapSeekEnabled: Boolean = true,
    val subtitlesEnabled: Boolean = true,
    val subtitleSizeSp: Float = 18f,
    val subtitleColorArgb: Long = 0xFFFFFFFF,
    val subtitleBottomPaddingFraction: Float = 0.08f,
    val subtitleDelayMs: Long = 0L,
    val equalizerEnabled: Boolean = false,
    val equalizerPresetIndex: Int = 0,
    val appLanguage: String = "en",
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = true,
    val hasVaultPin: Boolean = false,
    val vaultPinHash: String = "",
    val layoutMode: LayoutMode = LayoutMode.GRID,
    val sortField: SortField = SortField.DATE,
    val sortOrder: SortOrder = SortOrder.DESC
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val IS_DARK_MODE = booleanPreferencesKey("is_dark_mode")
        val GLASS_INTENSITY = floatPreferencesKey("glass_intensity")
        val BLUR_RADIUS = floatPreferencesKey("blur_radius")
        val TRANSPARENCY = floatPreferencesKey("transparency")
        val CUSTOM_ACCENT = longPreferencesKey("custom_accent")
        val HAS_CUSTOM_ACCENT = booleanPreferencesKey("has_custom_accent")

        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val RESUME_PLAYBACK = booleanPreferencesKey("resume_playback")
        val BG_AUDIO_FOR_VIDEO = booleanPreferencesKey("bg_audio_for_video")
        val AUTO_ENTER_PIP = booleanPreferencesKey("auto_enter_pip")
        val SEEK_STEP_SECONDS = intPreferencesKey("seek_step_seconds")

        val BRIGHTNESS_GESTURE = booleanPreferencesKey("brightness_gesture")
        val VOLUME_GESTURE = booleanPreferencesKey("volume_gesture")
        val DOUBLE_TAP_SEEK = booleanPreferencesKey("double_tap_seek")

        val SUBTITLES_ENABLED = booleanPreferencesKey("subtitles_enabled")
        val SUBTITLE_SIZE_SP = floatPreferencesKey("subtitle_size_sp")
        val SUBTITLE_COLOR = longPreferencesKey("subtitle_color")
        val SUBTITLE_BOTTOM_PAD = floatPreferencesKey("subtitle_bottom_pad")
        val SUBTITLE_DELAY_MS = longPreferencesKey("subtitle_delay_ms")

        val EQUALIZER_ENABLED = booleanPreferencesKey("equalizer_enabled")
        val EQUALIZER_PRESET = intPreferencesKey("equalizer_preset")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")

        val LAYOUT_MODE = stringPreferencesKey("layout_mode")
        val SORT_FIELD = stringPreferencesKey("sort_field")
        val SORT_ORDER = stringPreferencesKey("sort_order")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        val hasCustomAccent = prefs[Keys.HAS_CUSTOM_ACCENT] ?: false
        val customAccent = if (hasCustomAccent) prefs[Keys.CUSTOM_ACCENT] else null
        AppPreferences(
            themeConfig = ThemeConfig(
                preset = GlassThemePreset.fromId(prefs[Keys.THEME_PRESET] ?: GlassThemePreset.ROSE_GLASS.id),
                isDarkMode = prefs[Keys.IS_DARK_MODE] ?: true,
                glassIntensity = prefs[Keys.GLASS_INTENSITY] ?: 0.72f,
                blurRadiusDp = prefs[Keys.BLUR_RADIUS] ?: 20f,
                transparency = prefs[Keys.TRANSPARENCY] ?: 0.24f,
                customAccentArgb = customAccent
            ),
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            aspectRatioMode = runCatching {
                AspectRatioMode.valueOf(prefs[Keys.ASPECT_RATIO] ?: AspectRatioMode.FIT.name)
            }.getOrDefault(AspectRatioMode.FIT),
            resumePlayback = prefs[Keys.RESUME_PLAYBACK] ?: true,
            backgroundAudioForVideo = prefs[Keys.BG_AUDIO_FOR_VIDEO] ?: true,
            autoEnterPip = prefs[Keys.AUTO_ENTER_PIP] ?: true,
            seekStepSeconds = prefs[Keys.SEEK_STEP_SECONDS] ?: 10,
            brightnessGestureEnabled = prefs[Keys.BRIGHTNESS_GESTURE] ?: true,
            volumeGestureEnabled = prefs[Keys.VOLUME_GESTURE] ?: true,
            doubleTapSeekEnabled = prefs[Keys.DOUBLE_TAP_SEEK] ?: true,
            subtitlesEnabled = prefs[Keys.SUBTITLES_ENABLED] ?: true,
            subtitleSizeSp = prefs[Keys.SUBTITLE_SIZE_SP] ?: 18f,
            subtitleColorArgb = prefs[Keys.SUBTITLE_COLOR] ?: 0xFFFFFFFF,
            subtitleBottomPaddingFraction = prefs[Keys.SUBTITLE_BOTTOM_PAD] ?: 0.08f,
            subtitleDelayMs = prefs[Keys.SUBTITLE_DELAY_MS] ?: 0L,
            equalizerEnabled = prefs[Keys.EQUALIZER_ENABLED] ?: false,
            equalizerPresetIndex = prefs[Keys.EQUALIZER_PRESET] ?: 0,
            appLanguage = prefs[Keys.APP_LANGUAGE] ?: "en",
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: true,
            hasVaultPin = !(prefs[Keys.VAULT_PIN_HASH].isNullOrBlank()),
            vaultPinHash = prefs[Keys.VAULT_PIN_HASH] ?: "",
            layoutMode = runCatching {
                LayoutMode.valueOf(prefs[Keys.LAYOUT_MODE] ?: LayoutMode.GRID.name)
            }.getOrDefault(LayoutMode.GRID),
            sortField = runCatching {
                SortField.valueOf(prefs[Keys.SORT_FIELD] ?: SortField.DATE.name)
            }.getOrDefault(SortField.DATE),
            sortOrder = runCatching {
                SortOrder.valueOf(prefs[Keys.SORT_ORDER] ?: SortOrder.DESC.name)
            }.getOrDefault(SortOrder.DESC)
        )
    }

    suspend fun saveThemeConfig(config: ThemeConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_PRESET] = config.preset.id
            prefs[Keys.IS_DARK_MODE] = config.isDarkMode
            prefs[Keys.GLASS_INTENSITY] = config.glassIntensity
            prefs[Keys.BLUR_RADIUS] = config.blurRadiusDp
            prefs[Keys.TRANSPARENCY] = config.transparency
            if (config.customAccentArgb != null) {
                prefs[Keys.HAS_CUSTOM_ACCENT] = true
                prefs[Keys.CUSTOM_ACCENT] = config.customAccentArgb
            } else {
                prefs[Keys.HAS_CUSTOM_ACCENT] = false
            }
        }
    }

    suspend fun updatePreferences(transform: suspend (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { transform(it) }
    }

    suspend fun setAppLanguage(lang: String) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = lang }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setVaultPin(pin: String) {
        val hash = createPinHash(pin)
        context.dataStore.edit { it[Keys.VAULT_PIN_HASH] = hash }
    }

    suspend fun clearVaultPin() {
        context.dataStore.edit { it.remove(Keys.VAULT_PIN_HASH) }
    }

    fun verifyVaultPin(pin: String, storedHash: String): Boolean {
        return verifyPinHash(pin, storedHash)
    }

    companion object {
        private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
        private const val PBKDF2_ITERATIONS = 12_000
        private const val SALT_BYTES = 16
        private const val KEY_BITS = 256

        fun createPinHash(pin: String): String {
            val salt = ByteArray(SALT_BYTES)
            java.security.SecureRandom().nextBytes(salt)
            val derived = pbkdf2(pin, salt)
            val saltHex = salt.joinToString("") { "%02x".format(it) }
            val hashHex = derived.joinToString("") { "%02x".format(it) }
            return "pbkdf2$$saltHex$$hashHex"
        }

        fun verifyPinHash(pin: String, storedHash: String): Boolean {
            if (storedHash.isBlank() || pin.isBlank()) return false
            if (storedHash.startsWith("pbkdf2$")) {
                val parts = storedHash.split('$')
                if (parts.size != 3) return false
                val salt = runCatching { hexToBytes(parts[1]) }.getOrNull() ?: return false
                val expected = runCatching { hexToBytes(parts[2]) }.getOrNull() ?: return false
                val actual = pbkdf2(pin, salt)
                return java.security.MessageDigest.isEqual(actual, expected)
            }
            // Legacy SHA-256 fallback
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            val legacyBytes = digest.digest(("freevideo_vault_salt_v1:$pin").toByteArray(Charsets.UTF_8))
            val legacyHex = legacyBytes.joinToString("") { "%02x".format(it) }
            return java.security.MessageDigest.isEqual(
                legacyHex.toByteArray(Charsets.UTF_8),
                storedHash.toByteArray(Charsets.UTF_8)
            )
        }

        private fun pbkdf2(pin: String, salt: ByteArray): ByteArray {
            val spec = javax.crypto.spec.PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
            val factory = javax.crypto.SecretKeyFactory.getInstance(PBKDF2_ALGO)
            return factory.generateSecret(spec).encoded
        }

        private fun hexToBytes(hex: String): ByteArray {
            require(hex.length % 2 == 0)
            return ByteArray(hex.length / 2) { idx ->
                hex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
            }
        }
    }

    suspend fun setLayoutMode(mode: LayoutMode) {
        context.dataStore.edit { it[Keys.LAYOUT_MODE] = mode.name }
    }

    suspend fun setSort(field: SortField, order: SortOrder) {
        context.dataStore.edit {
            it[Keys.SORT_FIELD] = field.name
            it[Keys.SORT_ORDER] = order.name
        }
    }

    suspend fun setSubtitleSettings(
        enabled: Boolean,
        sizeSp: Float,
        colorArgb: Long,
        bottomPaddingFraction: Float,
        delayMs: Long
    ) {
        context.dataStore.edit {
            it[Keys.SUBTITLES_ENABLED] = enabled
            it[Keys.SUBTITLE_SIZE_SP] = sizeSp
            it[Keys.SUBTITLE_COLOR] = colorArgb
            it[Keys.SUBTITLE_BOTTOM_PAD] = bottomPaddingFraction
            it[Keys.SUBTITLE_DELAY_MS] = delayMs
        }
    }

    suspend fun setPlayerSettings(
        speed: Float,
        aspect: AspectRatioMode,
        resume: Boolean,
        bgAudio: Boolean,
        autoPip: Boolean,
        seekStepSec: Int
    ) {
        context.dataStore.edit {
            it[Keys.PLAYBACK_SPEED] = speed
            it[Keys.ASPECT_RATIO] = aspect.name
            it[Keys.RESUME_PLAYBACK] = resume
            it[Keys.BG_AUDIO_FOR_VIDEO] = bgAudio
            it[Keys.AUTO_ENTER_PIP] = autoPip
            it[Keys.SEEK_STEP_SECONDS] = seekStepSec
        }
    }

    suspend fun setGestureSettings(
        brightness: Boolean,
        volume: Boolean,
        doubleTapSeek: Boolean
    ) {
        context.dataStore.edit {
            it[Keys.BRIGHTNESS_GESTURE] = brightness
            it[Keys.VOLUME_GESTURE] = volume
            it[Keys.DOUBLE_TAP_SEEK] = doubleTapSeek
        }
    }

    suspend fun setEqualizer(enabled: Boolean, presetIndex: Int) {
        context.dataStore.edit {
            it[Keys.EQUALIZER_ENABLED] = enabled
            it[Keys.EQUALIZER_PRESET] = presetIndex
        }
    }
}

package com.example

import com.example.data.model.HttpNetworkMediaSourceProvider
import com.example.player.SubtitleParser
import com.example.ui.theme.GlassColors
import com.example.ui.theme.GlassThemePreset
import com.example.ui.theme.ThemeConfig
import com.example.util.Formatters
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeVideoUnitTests {

    @Test
    fun srtAndVttParserExtractsCuesAndAppliesDelay() {
        val srt = """
            1
            00:00:01,000 --> 00:00:03,000
            Hello Liquid Glass

            2
            00:00:04,000 --> 00:00:06,000
            Second Line
        """.trimIndent()

        val cues = SubtitleParser.parseSrt(srt)
        assertEquals(2, cues.size)
        assertEquals("Hello Liquid Glass", SubtitleParser.activeTextAt(cues, 2000L, 0L))
        assertEquals("", SubtitleParser.activeTextAt(cues, 2000L, 1500L))
        assertEquals("Hello Liquid Glass", SubtitleParser.activeTextAt(cues, 2500L, 1000L))

        val vtt = """
            WEBVTT

            00:01.000 --> 00:03.500
            <b>Welcome</b>
        """.trimIndent()
        val vttCues = SubtitleParser.parseVtt(vtt)
        assertEquals(1, vttCues.size)
        assertEquals("Welcome", vttCues.first().text)
    }

    @Test
    fun formattersOutputExpectedDurationSizeAndDelay() {
        assertEquals("01:05", Formatters.formatDuration(65_000L))
        assertEquals("1:01:01", Formatters.formatDuration(3_661_000L))
        assertEquals("1.0 MB", Formatters.formatFileSize(1024L * 1024L))
        assertEquals("+1.5s", Formatters.formatDelayMs(1500L))
    }

    @Test
    fun allFiveLiquidGlassThemePresetsBuildDistinctPalettes() {
        val palettes = GlassThemePreset.entries.map { preset ->
            GlassColors.buildPalette(ThemeConfig(preset = preset, isDarkMode = true))
        }
        assertEquals(5, palettes.size)
        assertNotEquals(palettes[0].accent, palettes[1].accent)
        val lightRose = GlassColors.buildPalette(ThemeConfig(preset = GlassThemePreset.ROSE_GLASS, isDarkMode = false))
        assertEquals(false, lightRose.isDark)
    }

    @Test
    fun httpNetworkProviderValidatesHttpAndHttpsUrlsOnly() = runTest {
        val provider = HttpNetworkMediaSourceProvider()
        assertTrue(provider.validateEndpoint("https://example.com/video.mp4").isSuccess)
        assertTrue(provider.validateEndpoint("http://192.168.1.5/stream.m3u8").isSuccess)
        assertTrue(provider.validateEndpoint("ftp://invalid.example.com/file.mp4").isFailure)
    }

    @Test
    fun dateGroupingHeadersAndResolutionLabelsFormatCorrectly() {
        val nowMs = 1_700_000_000_000L
        assertEquals("Today", Formatters.formatDateGroupHeader(nowMs / 1000L, nowMs))
        assertEquals("Yesterday", Formatters.formatDateGroupHeader((nowMs - 86_400_000L) / 1000L, nowMs))
        assertEquals("This Week", Formatters.formatDateGroupHeader((nowMs - 3L * 86_400_000L) / 1000L, nowMs))

        val hdItem = com.example.data.model.MediaItemModel(
            uri = "content://media/1",
            title = "Sample",
            displayName = "Sample.mp4",
            folderName = "Movies",
            folderPath = "Movies",
            durationMs = 12_000L,
            sizeBytes = 1024L,
            dateAddedSec = 100L,
            dateModifiedSec = 100L,
            mimeType = "video/mp4",
            resolution = "1920×1080"
        )
        assertEquals("1080p", hdItem.shortResolutionLabel)
        assertEquals("4K", hdItem.copy(resolution = "3840×2160").shortResolutionLabel)
    }

    @Test
    fun pinHashingUsesRandomSaltsAndValidatesCorrectly() {
        val hashA = com.example.data.preferences.PreferencesRepository.createPinHash("246810")
        val hashB = com.example.data.preferences.PreferencesRepository.createPinHash("246810")

        assertTrue(hashA.startsWith("pbkdf2$"))
        assertNotEquals(hashA, hashB)
        assertTrue(com.example.data.preferences.PreferencesRepository.verifyPinHash("246810", hashA))
        assertTrue(com.example.data.preferences.PreferencesRepository.verifyPinHash("246810", hashB))
        assertEquals(false, com.example.data.preferences.PreferencesRepository.verifyPinHash("135790", hashA))
        assertEquals(false, com.example.data.preferences.PreferencesRepository.verifyPinHash("", hashA))
    }

    @Test
    fun chunkedVaultEncryptionRoundTripsMultiChunkPayloads() {
        val keyGen = javax.crypto.KeyGenerator.getInstance("AES")
        keyGen.init(256)
        val secretKey = keyGen.generateKey()

        val manager = com.example.security.VaultCryptoManager(context = null, keyOverride = secretKey)
        // 1.3 MB payload spanning multiple 512KB chunks
        val original = ByteArray(1_300_000) { idx -> (idx * 31 + 7).toByte() }
        val encryptedOut = java.io.ByteArrayOutputStream()
        manager.encryptStreamV2(java.io.ByteArrayInputStream(original), encryptedOut)
        val encryptedBytes = encryptedOut.toByteArray()

        assertTrue(encryptedBytes.size > original.size)
        val decryptedOut = java.io.ByteArrayOutputStream()
        manager.decryptStream({ java.io.ByteArrayInputStream(encryptedBytes) }, decryptedOut)
        assertTrue(original.contentEquals(decryptedOut.toByteArray()))
    }
}

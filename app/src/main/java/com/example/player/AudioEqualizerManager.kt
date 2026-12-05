package com.example.player

import android.media.audiofx.Equalizer
import androidx.compose.runtime.Immutable

@Immutable
data class EqualizerBandUi(
    val bandIndex: Short,
    val centerFreqHz: Int,
    val minLevelMb: Short,
    val maxLevelMb: Short,
    val currentLevelMb: Short
)

@Immutable
data class EqualizerState(
    val isSupported: Boolean = false,
    val isEnabled: Boolean = false,
    val presets: List<String> = emptyList(),
    val selectedPresetIndex: Int = 0,
    val bands: List<EqualizerBandUi> = emptyList()
)

class AudioEqualizerManager {
    private var equalizer: Equalizer? = null
    private var attachedSessionId: Int = -1

    fun attachToSession(audioSessionId: Int, enabled: Boolean, presetIndex: Int): EqualizerState {
        if (audioSessionId <= 0) return EqualizerState(isSupported = false)
        if (attachedSessionId != audioSessionId || equalizer == null) {
            release()
            runCatching {
                equalizer = Equalizer(0, audioSessionId).apply {
                    this.enabled = enabled
                    if (presetIndex in 0 until numberOfPresets.toInt()) {
                        usePreset(presetIndex.toShort())
                    }
                }
                attachedSessionId = audioSessionId
            }.onFailure {
                equalizer = null
                return EqualizerState(isSupported = false)
            }
        } else {
            runCatching { equalizer?.enabled = enabled }
        }
        return readState()
    }

    fun setEnabled(enabled: Boolean): EqualizerState {
        runCatching { equalizer?.enabled = enabled }
        return readState()
    }

    fun selectPreset(index: Int): EqualizerState {
        runCatching {
            val eq = equalizer ?: return@runCatching
            if (index in 0 until eq.numberOfPresets.toInt()) {
                eq.usePreset(index.toShort())
            }
        }
        return readState()
    }

    fun setBandLevel(bandIndex: Short, levelMb: Short): EqualizerState {
        runCatching {
            val eq = equalizer ?: return@runCatching
            val min = eq.bandLevelRange[0]
            val max = eq.bandLevelRange[1]
            eq.setBandLevel(bandIndex, levelMb.coerceIn(min, max))
        }
        return readState()
    }

    fun readState(): EqualizerState {
        val eq = equalizer ?: return EqualizerState(isSupported = false)
        return runCatching {
            val range = eq.bandLevelRange
            val minMb = range[0]
            val maxMb = range[1]
            val bands = (0 until eq.numberOfBands.toInt()).map { idx ->
                val shortIdx = idx.toShort()
                EqualizerBandUi(
                    bandIndex = shortIdx,
                    centerFreqHz = eq.getCenterFreq(shortIdx) / 1000,
                    minLevelMb = minMb,
                    maxLevelMb = maxMb,
                    currentLevelMb = eq.getBandLevel(shortIdx)
                )
            }
            val presets = (0 until eq.numberOfPresets.toInt()).map { idx ->
                eq.getPresetName(idx.toShort())
            }
            EqualizerState(
                isSupported = true,
                isEnabled = eq.enabled,
                presets = presets,
                selectedPresetIndex = eq.currentPreset.toInt().coerceAtLeast(0),
                bands = bands
            )
        }.getOrDefault(EqualizerState(isSupported = false))
    }

    fun release() {
        runCatching { equalizer?.release() }
        equalizer = null
        attachedSessionId = -1
    }
}

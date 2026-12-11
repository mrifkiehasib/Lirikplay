package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.example.data.local.EqualizerPreset
import com.example.data.local.EqualizerSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class EqualizerHardwareInfo(
    val isAttached: Boolean = false,
    val eqSupported: Boolean = true,
    val bassBoostSupported: Boolean = true,
    val virtualizerSupported: Boolean = true,
    val minBandLevelMb: Int = -1500,
    val maxBandLevelMb: Int = 1500,
    val bandCenterFreqsHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
)

class EqualizerManager {

    private var currentSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    private var latestSettings: EqualizerSettings = EqualizerSettings()

    private val _hardwareInfo = MutableStateFlow(EqualizerHardwareInfo())
    val hardwareInfo: StateFlow<EqualizerHardwareInfo> = _hardwareInfo.asStateFlow()

    @Synchronized
    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        if (audioSessionId == currentSessionId && equalizer != null) {
            applySettings(latestSettings)
            return
        }

        releaseEffects()
        currentSessionId = audioSessionId

        var eqSupported = false
        var minMb = -1500
        var maxMb = 1500
        var freqs = listOf(60, 230, 910, 3600, 14000)

        try {
            val eq = Equalizer(0, audioSessionId)
            equalizer = eq
            eqSupported = true
            val range = eq.bandLevelRange
            minMb = range[0].toInt()
            maxMb = range[1].toInt()
            val bandCount = eq.numberOfBands.toInt().coerceIn(1, 10)
            freqs = (0 until bandCount).map { band ->
                (eq.getCenterFreq(band.toShort()) / 1000.0).roundToInt()
            }
        } catch (_: Throwable) {
            equalizer = null
        }

        var bassSupported = false
        try {
            val bass = BassBoost(0, audioSessionId)
            bassBoost = bass
            bassSupported = bass.strengthSupported
        } catch (_: Throwable) {
            bassBoost = null
        }

        var virtSupported = false
        try {
            val virt = Virtualizer(0, audioSessionId)
            virtualizer = virt
            virtSupported = virt.strengthSupported
        } catch (_: Throwable) {
            virtualizer = null
        }

        _hardwareInfo.value = EqualizerHardwareInfo(
            isAttached = true,
            eqSupported = eqSupported,
            bassBoostSupported = bassSupported,
            virtualizerSupported = virtSupported,
            minBandLevelMb = minMb,
            maxBandLevelMb = maxMb,
            bandCenterFreqsHz = freqs,
        )

        applySettings(latestSettings)
    }

    @Synchronized
    fun applySettings(settings: EqualizerSettings) {
        latestSettings = settings
        val info = _hardwareInfo.value

        try {
            equalizer?.let { eq ->
                eq.enabled = settings.enabled
                val bandCount = eq.numberOfBands.toInt()
                val sourceBands = if (settings.preset != EqualizerPreset.CUSTOM) {
                    settings.preset.bandOffsetsMb
                } else {
                    settings.bandLevelsMb
                }
                for (band in 0 until bandCount) {
                    val targetMb = sourceBands.getOrElse(band) { 0 }
                        .coerceIn(info.minBandLevelMb, info.maxBandLevelMb)
                        .toShort()
                    eq.setBandLevel(band.toShort(), targetMb)
                }
            }
        } catch (_: Throwable) {
        }

        try {
            bassBoost?.let { bass ->
                bass.enabled = settings.enabled && settings.bassBoostStrength > 0
                if (bass.strengthSupported) {
                    bass.setStrength(settings.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        } catch (_: Throwable) {
        }

        try {
            virtualizer?.let { virt ->
                virt.enabled = settings.enabled && settings.virtualizerStrength > 0
                if (virt.strengthSupported) {
                    virt.setStrength(settings.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        } catch (_: Throwable) {
        }
    }

    @Synchronized
    fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        currentSessionId = 0
    }
}

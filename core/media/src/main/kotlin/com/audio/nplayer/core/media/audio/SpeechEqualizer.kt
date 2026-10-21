package com.audio.nplayer.core.media.audio

import android.media.audiofx.Equalizer
import com.audio.nplayer.core.model.EqualizerPreset

/** Target gain (dB) of each preset at a frequency; pure so it can be unit tested. */
object EqualizerCurves {
    fun gainDb(preset: EqualizerPreset, hz: Int): Float = when (preset) {
        EqualizerPreset.OFF -> 0f
        EqualizerPreset.VOICE_CLARITY -> when {
            hz < 150 -> -6f
            hz < 400 -> -2f
            hz < 1_000 -> 0f
            hz < 5_000 -> 4f
            else -> 1f
        }
        EqualizerPreset.BASS_CUT -> when {
            hz < 250 -> -9f
            hz < 600 -> -3f
            else -> 0f
        }
        EqualizerPreset.CAR -> when {
            hz < 150 -> -3f
            hz < 500 -> 1f
            hz < 5_000 -> 5f
            else -> 2f
        }
        EqualizerPreset.LESS_HISS -> when {
            hz < 3_000 -> 0f
            hz < 6_000 -> -2f
            else -> -7f
        }
    }

    /** Millibels for the platform equalizer, clamped to the band range it reports. */
    fun levelMb(preset: EqualizerPreset, centerMilliHz: Int, minMb: Short, maxMb: Short): Short =
        (gainDb(preset, centerMilliHz / 1_000) * 100).toInt().coerceIn(minMb.toInt(), maxMb.toInt()).toShort()
}

/**
 * The platform [Equalizer] attached to the player's audio session. Some phones don't offer
 * one (or deny it to apps); then presets are simply ignored and playback is unaffected.
 */
internal class SpeechEqualizer {
    private var equalizer: Equalizer? = null
    private var sessionId = 0
    private var preset = EqualizerPreset.OFF

    fun attach(audioSessionId: Int) {
        if (audioSessionId == sessionId) return
        release()
        sessionId = audioSessionId
        apply()
    }

    fun setPreset(new: EqualizerPreset) {
        if (new == preset) return
        preset = new
        apply()
    }

    fun release() {
        runCatching { equalizer?.release() }
        equalizer = null
    }

    private fun apply() {
        if (preset == EqualizerPreset.OFF) {
            runCatching { equalizer?.enabled = false }
            return
        }
        if (sessionId == 0) return
        val eq = equalizer ?: runCatching { Equalizer(0, sessionId) }.getOrNull()?.also { equalizer = it } ?: return
        runCatching {
            val (min, max) = eq.bandLevelRange.let { it[0] to it[1] }
            for (band in 0 until eq.numberOfBands) {
                val b = band.toShort()
                eq.setBandLevel(b, EqualizerCurves.levelMb(preset, eq.getCenterFreq(b), min, max))
            }
            eq.enabled = true
        }
    }
}

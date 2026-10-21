package com.audio.nplayer.core.model

enum class AutoRewindMode { SMART, FIXED, OFF }

/** Equalizer presets for speech (platform equalizer on the playback session). */
enum class EqualizerPreset { OFF, VOICE_CLARITY, BASS_CUT, CAR, LESS_HISS }

/** Playback preferences (Settings → Playback). */
data class PlaybackSettings(
    val defaultSpeed: Float = 1.0f,
    val autoRewindMode: AutoRewindMode = AutoRewindMode.SMART,
    val fixedRewindMs: Long = 10_000,
    val skipBackMs: Long = 30_000,
    val skipForwardMs: Long = 30_000,
    /** Bluetooth devices / other apps may start playback (not just pause or skip). */
    val allowExternalStart: Boolean = true,
    /** Cut long pauses (Media3 silence skipping). */
    val skipSilence: Boolean = false,
    /** Extra gain for quiet narration, 0 = off. One of [VOICE_BOOST_STEPS]. */
    val voiceBoostDb: Int = 0,
    /** Both ears get the same signal. */
    val monoAudio: Boolean = false,
    val equalizer: EqualizerPreset = EqualizerPreset.OFF,
) {
    companion object {
        val VOICE_BOOST_STEPS = listOf(0, 3, 6, 9)
    }
}

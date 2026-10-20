package com.audio.nplayer.core.model

enum class AutoRewindMode { SMART, FIXED, OFF }

/** Playback preferences the service needs now; the Settings UI for them arrives in M7. */
data class PlaybackSettings(
    val defaultSpeed: Float = 1.0f,
    val autoRewindMode: AutoRewindMode = AutoRewindMode.SMART,
    val fixedRewindMs: Long = 10_000,
    val skipBackMs: Long = 30_000,
    val skipForwardMs: Long = 30_000,
)

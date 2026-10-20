package com.audio.nplayer.core.model

/** User preferences for the sleep timer. */
data class SleepSettings(
    /** Minutes used by "Start default timer" and pre-selected in the timer sheet. */
    val defaultMinutes: Int = 30,
    /** Lower the volume over the last [SleepTimerState.FADE_MS] before pausing. */
    val fadeOut: Boolean = true,
    /** Shaking the phone restarts a running timer (or one that just fired). */
    val shakeToExtend: Boolean = true,
) {
    companion object {
        val PRESET_MINUTES = listOf(5, 10, 15, 30, 45, 60, 90)
    }
}

/** What the sleep timer is doing, as seen by the UI. */
sealed interface SleepTimerState {
    data object Off : SleepTimerState

    /**
     * Counts down only while audio is playing. [remainingMs] was measured at [atElapsedMs]
     * (SystemClock.elapsedRealtime); while [running] the UI subtracts the time since then.
     */
    data class Countdown(val totalMs: Long, val remainingMs: Long, val atElapsedMs: Long, val running: Boolean) : SleepTimerState {
        fun remainingAt(nowElapsedMs: Long): Long =
            if (running) (remainingMs - (nowElapsedMs - atElapsedMs)).coerceAtLeast(0) else remainingMs
    }

    /** Pauses when the current chapter ends. */
    data object EndOfChapter : SleepTimerState

    companion object {
        const val FADE_MS = 30_000L
    }
}

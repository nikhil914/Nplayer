package com.audio.nplayer.core.media.logic

import com.audio.nplayer.core.model.AutoRewindMode

/**
 * How far to rewind when resuming after a pause:
 * paused < 1 min → none; 1–10 min → 5 s; 10 min–1 h → 15 s; > 1 h → 30 s.
 * Fixed mode always rewinds by the fixed amount (after any pause); Off never rewinds.
 * Never rewinds across the start of the book.
 */
object AutoRewind {

    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE

    fun rewindMs(pausedForMs: Long, mode: AutoRewindMode, fixedMs: Long = 10_000): Long = when (mode) {
        AutoRewindMode.OFF -> 0
        AutoRewindMode.FIXED -> if (pausedForMs > 0) fixedMs else 0
        AutoRewindMode.SMART -> when {
            pausedForMs < MINUTE -> 0
            pausedForMs < 10 * MINUTE -> 5_000
            pausedForMs < HOUR -> 15_000
            else -> 30_000
        }
    }

    /** Resume target on the global timeline, clamped to the start of the book. */
    fun resumeAt(globalMs: Long, pausedForMs: Long, mode: AutoRewindMode, fixedMs: Long = 10_000): Long =
        (globalMs - rewindMs(pausedForMs, mode, fixedMs)).coerceAtLeast(0)
}

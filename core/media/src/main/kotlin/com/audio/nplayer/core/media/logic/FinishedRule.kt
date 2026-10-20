package com.audio.nplayer.core.media.logic

/** A book is finished once playback reaches the last 30 s of its last file. */
object FinishedRule {
    const val FINISH_WINDOW_MS = 30_000L

    fun isFinished(globalMs: Long, totalMs: Long): Boolean =
        totalMs > 0 && globalMs >= (totalMs - FINISH_WINDOW_MS).coerceAtLeast(0)
}

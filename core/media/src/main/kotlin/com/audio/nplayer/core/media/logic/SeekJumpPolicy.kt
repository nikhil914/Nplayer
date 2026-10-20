package com.audio.nplayer.core.media.logic

/** Jumps of more than a minute (chapter tap, scrub, bookmark) are recorded so they can be undone. */
object SeekJumpPolicy {
    const val THRESHOLD_MS = 60_000L
    const val HISTORY_PER_BOOK = 20

    fun isLargeJump(fromMs: Long, toMs: Long): Boolean = kotlin.math.abs(toMs - fromMs) > THRESHOLD_MS
}

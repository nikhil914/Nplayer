package com.audio.nplayer.core.media.logic

import com.audio.nplayer.core.model.SleepStop

/**
 * Remembers where the sleep timer was set and where the listener last did something, so the way
 * back is known if the timer stops a book they slept through.
 */
class DozeTracker {
    private var bookId: Long? = null
    private var timerStartMs = 0L
    private var lastTouchMs = 0L

    fun onTimerStarted(bookId: Long, positionMs: Long) {
        this.bookId = bookId
        timerStartMs = positionMs
        lastTouchMs = positionMs
    }

    /** Play, pause, a shake, "+10 min": the listener is awake at [positionMs]. */
    fun onTouch(bookId: Long, positionMs: Long) {
        val current = this.bookId ?: return
        if (current == bookId) lastTouchMs = positionMs else onTimerStarted(bookId, positionMs)
    }

    /** After a big jump the place where the timer was set is no longer on the way back. */
    fun onSeek(bookId: Long, fromMs: Long, toMs: Long) {
        onTouch(bookId, toMs)
        if (this.bookId != null && SeekJumpPolicy.isLargeJump(fromMs, toMs)) timerStartMs = toMs
    }

    fun onTimerFired(bookId: Long, stoppedMs: Long, nowMs: Long): SleepStop? {
        val stop = if (this.bookId == bookId) SleepStop(bookId, timerStartMs, lastTouchMs, stoppedMs, nowMs) else null
        clear()
        return stop
    }

    fun clear() {
        bookId = null
    }
}

package com.audio.nplayer.core.media.logic

/**
 * Turns play/pause events into listening sessions for the stats screen.
 *
 * - Time counts while audio actually plays (wall time: what the listener spent, at any speed).
 * - Stretches shorter than [MIN_MS] are dropped (a tap on play by accident).
 * - Long stretches are closed every [CHECKPOINT_MS] and a new one opened, so a killed process
 *   loses at most a few minutes.
 */
class ListeningSessionTracker(
    private val wallClock: () -> Long,
    private val elapsedClock: () -> Long,
) {
    data class Session(val bookId: Long, val startedAt: Long, val endedAt: Long, val listenedMs: Long, val silenceSkippedMs: Long)

    private data class Open(val bookId: Long, val startedAt: Long, val startedElapsed: Long, val skippedAtStart: Long)

    private var open: Open? = null

    val isOpen: Boolean get() = open != null

    /** Playback started (or continued) on [bookId]; [skippedMs] = the silence counter now. */
    fun start(bookId: Long, skippedMs: Long): Session? {
        val current = open
        if (current?.bookId == bookId) return null
        val closed = if (current != null) stop(skippedMs) else null
        open = Open(bookId, wallClock(), elapsedClock(), skippedMs)
        return closed
    }

    /** Playback paused, stopped or the book unloaded. */
    fun stop(skippedMs: Long): Session? {
        val o = open ?: return null
        open = null
        val listened = elapsedClock() - o.startedElapsed
        if (listened < MIN_MS) return null
        return Session(o.bookId, o.startedAt, o.startedAt + listened, listened, (skippedMs - o.skippedAtStart).coerceAtLeast(0))
    }

    /** Called periodically while playing: closes and reopens a long session. */
    fun checkpoint(skippedMs: Long): Session? {
        val o = open ?: return null
        if (elapsedClock() - o.startedElapsed < CHECKPOINT_MS) return null
        val closed = stop(skippedMs)
        open = Open(o.bookId, wallClock(), elapsedClock(), skippedMs)
        return closed
    }

    companion object {
        const val MIN_MS = 5_000L
        const val CHECKPOINT_MS = 5 * 60_000L
    }
}

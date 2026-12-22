package com.audio.nplayer.core.model

import kotlin.math.abs

/** A place in a book the listener was at before. */
data class HistoryPoint(val kind: Kind, val positionMs: Long, val at: Long) {
    enum class Kind { STOPPED, JUMPED_FROM, SLEEP_STOPPED, LAST_TOUCH }
}

/** Builds "Position history" from what is already stored about a book. */
object PositionHistory {
    const val LIMIT = 20

    /** Long sessions are saved in pieces; pieces this close together are one stretch of listening. */
    private const val SAME_STRETCH_MS = 2_000L

    fun build(sessions: List<ListeningSession>, jumps: List<SeekHistoryEntry>, sleepStop: SleepStop?, limit: Int = LIMIT): List<HistoryPoint> {
        val ordered = sessions.sortedBy { it.startedAt }
        val stops = ordered.filterIndexed { i, session ->
            val next = ordered.getOrNull(i + 1)
            next == null || next.startedAt - session.endedAt > SAME_STRETCH_MS
        }.mapNotNull { s -> s.endPositionMs?.let { HistoryPoint(HistoryPoint.Kind.STOPPED, it, s.endedAt) } }
        val sleep = sleepStop?.let {
            listOf(
                HistoryPoint(HistoryPoint.Kind.SLEEP_STOPPED, it.stoppedMs, it.stoppedAt),
                HistoryPoint(HistoryPoint.Kind.LAST_TOUCH, it.lastTouchMs, it.stoppedAt),
            )
        }.orEmpty()
        val jumped = jumps.map { HistoryPoint(HistoryPoint.Kind.JUMPED_FROM, it.fromGlobalMs, it.createdAt) }

        // Sleep points come first so they win over the plain stop at the same place.
        val kept = mutableListOf<HistoryPoint>()
        for (point in sleep + (stops + jumped).sortedByDescending { it.at }) {
            if (kept.none { abs(it.positionMs - point.positionMs) < SleepStop.SAME_SPOT_MS }) kept += point
        }
        return kept.sortedByDescending { it.at }.take(limit)
    }
}

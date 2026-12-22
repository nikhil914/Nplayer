package com.audio.nplayer.core.model

import java.time.Instant
import java.time.ZoneId

/** The latest time a book was finished, and what it took since the finish before it. */
data class FinishSummary(val finishedAt: Long, val listenedMs: Long, val days: Int, val timesFinished: Int) {
    companion object {
        fun of(finishes: List<Long>, sessions: List<ListeningSession>, zone: ZoneId): FinishSummary? {
            val ordered = finishes.sorted()
            val last = ordered.lastOrNull() ?: return null
            val previous = ordered.getOrNull(ordered.size - 2) ?: Long.MIN_VALUE
            val own = sessions.filter { it.startedAt in (previous + 1)..last }
            return FinishSummary(
                finishedAt = last,
                listenedMs = own.sumOf { it.listenedMs },
                days = own.map { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }.distinct().size,
                timesFinished = ordered.size,
            )
        }
    }
}

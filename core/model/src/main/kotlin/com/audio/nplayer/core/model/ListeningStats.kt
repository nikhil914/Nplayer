package com.audio.nplayer.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayTotal(val date: LocalDate, val listenedMs: Long)

data class BookTotal(val bookId: Long, val listenedMs: Long)

/** Everything the Listening stats screen shows. */
data class ListeningStats(
    val todayMs: Long,
    val last7DaysMs: Long,
    /** Consecutive days with at least [ListeningStatsCalculator.STREAK_MIN_MS] of listening, up to today. */
    val streakDays: Int,
    /** The last [ListeningStatsCalculator.CHART_DAYS] days, oldest first, today last. */
    val days: List<DayTotal>,
    /** Most listened books, most first. */
    val topBooks: List<BookTotal>,
    val totalMs: Long,
    val silenceSavedMs: Long,
) {
    val isEmpty: Boolean get() = totalMs == 0L
}

object ListeningStatsCalculator {
    const val CHART_DAYS = 14
    const val TOP_BOOKS = 5
    const val STREAK_MIN_MS = 60_000L

    /** A session counts on the local day it started. */
    fun compute(sessions: List<ListeningSession>, nowMs: Long, zone: ZoneId): ListeningStats {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val byDay = sessions.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
            .mapValues { (_, list) -> list.sumOf { it.listenedMs } }
        val dayMs = { d: LocalDate -> byDay[d] ?: 0L }
        return ListeningStats(
            todayMs = dayMs(today),
            last7DaysMs = (0L until 7L).sumOf { dayMs(today.minusDays(it)) },
            streakDays = streak(today, dayMs),
            days = (CHART_DAYS - 1 downTo 0).map { DayTotal(today.minusDays(it.toLong()), dayMs(today.minusDays(it.toLong()))) },
            topBooks = sessions.groupBy { it.bookId }
                .map { (id, list) -> BookTotal(id, list.sumOf { it.listenedMs }) }
                .sortedByDescending { it.listenedMs }
                .take(TOP_BOOKS),
            totalMs = sessions.sumOf { it.listenedMs },
            silenceSavedMs = sessions.sumOf { it.silenceSkippedMs },
        )
    }

    /** Today not listened yet doesn't break the streak until the day is over. */
    private fun streak(today: LocalDate, dayMs: (LocalDate) -> Long): Int {
        var day = if (dayMs(today) >= STREAK_MIN_MS) today else today.minusDays(1)
        var count = 0
        while (dayMs(day) >= STREAK_MIN_MS) {
            count++
            day = day.minusDays(1)
        }
        return count
    }
}

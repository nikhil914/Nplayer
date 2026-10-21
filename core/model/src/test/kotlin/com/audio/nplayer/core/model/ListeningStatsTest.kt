package com.audio.nplayer.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class ListeningStatsTest {
    private val zone = ZoneId.of("Asia/Dubai")
    private val now = ZonedDateTime.of(2026, 10, 21, 15, 0, 0, 0, zone).toInstant().toEpochMilli()
    private fun at(day: Int, hour: Int) = ZonedDateTime.of(2026, 10, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli()
    private fun s(book: Long, day: Int, hour: Int, minutes: Long, saved: Long = 0) =
        ListeningSession(0, book, at(day, hour), at(day, hour) + minutes * 60_000, minutes * 60_000, saved)

    @Test
    fun `empty history`() {
        val stats = ListeningStatsCalculator.compute(emptyList(), now, zone)
        assertTrue(stats.isEmpty)
        assertEquals(0, stats.streakDays)
        assertEquals(14, stats.days.size)
        assertEquals(LocalDate.of(2026, 10, 21), stats.days.last().date)
    }

    @Test
    fun `today, last 7 days, totals and silence saved`() {
        val stats = ListeningStatsCalculator.compute(
            listOf(s(1, 21, 8, 30, saved = 60_000), s(1, 21, 12, 15), s(2, 15, 9, 40), s(2, 14, 9, 50), s(3, 1, 9, 5)),
            now, zone,
        )
        assertEquals(45 * 60_000L, stats.todayMs)
        assertEquals(85 * 60_000L, stats.last7DaysMs) // the 15th is 6 days ago; the 14th is not
        assertEquals(140 * 60_000L, stats.totalMs)
        assertEquals(60_000L, stats.silenceSavedMs)
        assertEquals(listOf(2L, 1L, 3L), stats.topBooks.map { it.bookId })
    }

    @Test
    fun `streak counts back from today, or from yesterday if today is still empty`() {
        val run = listOf(s(1, 18, 9, 10), s(1, 19, 9, 10), s(1, 20, 9, 10))
        assertEquals(3, ListeningStatsCalculator.compute(run, now, zone).streakDays)
        assertEquals(4, ListeningStatsCalculator.compute(run + s(1, 21, 9, 2), now, zone).streakDays)
        // Under a minute doesn't count, and a gap ends the streak.
        assertEquals(1, ListeningStatsCalculator.compute(listOf(s(1, 20, 9, 10), s(1, 18, 9, 10)), now, zone).streakDays)
    }

    @Test
    fun `a session counts on the local day it started`() {
        val lateNight = ListeningSession(0, 1, at(20, 23) + 50 * 60_000, at(21, 0) + 20 * 60_000, 30 * 60_000)
        val stats = ListeningStatsCalculator.compute(listOf(lateNight), now, zone)
        assertEquals(0L, stats.todayMs)
        assertEquals(30 * 60_000L, stats.days.first { it.date == LocalDate.of(2026, 10, 20) }.listenedMs)
    }
}

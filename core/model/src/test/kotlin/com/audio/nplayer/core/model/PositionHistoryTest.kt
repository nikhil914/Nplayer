package com.audio.nplayer.core.model

import com.audio.nplayer.core.model.HistoryPoint.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class PositionHistoryTest {
    private val min = 60_000L
    private fun session(from: Long, to: Long, startPos: Long?, endPos: Long?) =
        ListeningSession(0, 1, from, to, to - from, startPositionMs = startPos, endPositionMs = endPos)

    @Test
    fun `pieces of one stretch give a single stop, older sessions without positions give none`() {
        val points = PositionHistory.build(
            listOf(session(0, 5 * min, null, null), session(60 * min, 65 * min, 0, 5 * min), session(65 * min + 10, 70 * min, 5 * min, 10 * min)),
            jumps = emptyList(), sleepStop = null,
        )
        assertEquals(listOf(HistoryPoint(Kind.STOPPED, 10 * min, 70 * min)), points)
    }

    @Test
    fun `newest first, near-duplicates dropped, sleep stop wins over the plain stop`() {
        val points = PositionHistory.build(
            listOf(session(0, 30 * min, 0, 30 * min), session(100 * min, 130 * min, 30 * min, 60 * min)),
            jumps = listOf(SeekHistoryEntry(1, 1, 90 * min, 30 * min, 90 * min), SeekHistoryEntry(2, 1, 30 * min + 5_000, 0, 95 * min)),
            sleepStop = SleepStop(1, timerStartMs = 30 * min, lastTouchMs = 40 * min, stoppedMs = 60 * min, stoppedAt = 130 * min),
        )
        assertEquals(listOf(Kind.SLEEP_STOPPED, Kind.LAST_TOUCH, Kind.JUMPED_FROM, Kind.JUMPED_FROM), points.map { it.kind })
        assertEquals(listOf(60 * min, 40 * min, 30 * min + 5_000, 90 * min), points.map { it.positionMs })
    }

    @Test
    fun `sleep stop offers only places well before the stop and not the same one twice`() {
        val stop = SleepStop(1, timerStartMs = 10 * min, lastTouchMs = 15 * min, stoppedMs = 40 * min, stoppedAt = 0)
        assertEquals(listOf(SleepStop.Place.LAST_TOUCH, SleepStop.Place.TIMER_START), stop.offers.map { it.place })
        assertEquals(listOf(SleepStop.Place.LAST_TOUCH), stop.copy(lastTouchMs = 10 * min + 5_000).offers.map { it.place })
        assertEquals(listOf(SleepStop.Place.TIMER_START), stop.copy(lastTouchMs = 40 * min - 1_000).offers.map { it.place })
        assertFalse(stop.isOfferedAt(5 * min))
        assertTrue(stop.isOfferedAt(8 * 60 * min))
        assertFalse(stop.isOfferedAt(4 * 24 * 60 * min))
    }

    @Test
    fun `a finish covers the listening since the finish before it`() {
        val day = 24 * 60 * min
        val sessions = listOf(session(0, 60 * min, 0, 0), session(2 * day, 2 * day + 30 * min, 0, 0), session(3 * day, 3 * day + 30 * min, 0, 0))
        assertNull(FinishSummary.of(emptyList(), sessions, ZoneOffset.UTC))
        assertEquals(FinishSummary(3 * day + 1, 60 * min, 2, 2), FinishSummary.of(listOf(day, 3 * day + 1), sessions, ZoneOffset.UTC))
        assertEquals(FinishSummary(day, 60 * min, 1, 1), FinishSummary.of(listOf(day), sessions, ZoneOffset.UTC))
    }
}

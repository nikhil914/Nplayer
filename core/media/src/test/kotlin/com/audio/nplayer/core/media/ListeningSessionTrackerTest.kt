package com.audio.nplayer.core.media

import com.audio.nplayer.core.media.logic.ListeningSessionTracker
import com.audio.nplayer.core.media.logic.ListeningSessionTracker.Session
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ListeningSessionTrackerTest {
    private var wall = 1_000_000L
    private var elapsed = 0L
    private val tracker = ListeningSessionTracker({ wall }, { elapsed })
    private fun advance(ms: Long) { wall += ms; elapsed += ms }

    @Test
    fun `a play-pause stretch becomes one session with silence saved`() {
        tracker.start(7, skippedMs = 1_000)
        advance(60_000)
        assertEquals(Session(7, 1_000_000, 1_060_000, 60_000, 4_000), tracker.stop(skippedMs = 5_000))
        assertFalse(tracker.isOpen)
    }

    @Test
    fun `accidental taps under five seconds are dropped`() {
        tracker.start(7, 0)
        advance(4_000)
        assertNull(tracker.stop(0))
    }

    @Test
    fun `switching books closes the first session`() {
        tracker.start(1, 0)
        advance(30_000)
        assertEquals(1L, tracker.start(2, 0)?.bookId)
        assertNull("same book again is a no-op", tracker.start(2, 0))
        advance(10_000)
        assertEquals(Session(2, 1_030_000, 1_040_000, 10_000, 0), tracker.stop(0))
    }

    @Test
    fun `long sessions are cut every five minutes`() {
        tracker.start(3, 0)
        advance(4 * 60_000L)
        assertNull(tracker.checkpoint(0))
        advance(60_000)
        assertEquals(300_000L, tracker.checkpoint(2_000)?.listenedMs)
        advance(10_000)
        assertEquals(Session(3, 1_300_000, 1_310_000, 10_000, 1_000), tracker.stop(3_000))
    }

    @Test
    fun `sessions remember where they began and ended`() {
        tracker.start(1, 0, positionMs = 5_000)
        advance(30_000)
        tracker.onPosition(1, 35_000)
        tracker.onPosition(2, 0) // the next book is already loaded when the switch is noticed
        assertEquals(Session(1, 1_000_000, 1_030_000, 30_000, 0, 5_000, 35_000), tracker.start(2, 0, positionMs = 100))
        advance(5 * 60_000L)
        tracker.onPosition(2, 300_100)
        assertEquals(300_100L, tracker.checkpoint(0)?.endPositionMs)
        advance(10_000)
        tracker.onPosition(2, 310_100)
        assertEquals(300_100L to 310_100L, tracker.stop(0)?.let { it.startPositionMs to it.endPositionMs })
    }

    @Test
    fun `wall-clock changes don't distort listened time`() {
        tracker.start(1, 0)
        elapsed += 20_000
        wall -= 3_600_000 // timezone or manual clock change
        assertEquals(20_000L, tracker.stop(0)?.listenedMs)
    }
}

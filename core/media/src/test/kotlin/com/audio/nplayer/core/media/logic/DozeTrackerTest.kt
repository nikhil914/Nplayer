package com.audio.nplayer.core.media.logic

import com.audio.nplayer.core.model.SleepStop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DozeTrackerTest {
    private val min = 60_000L
    private val tracker = DozeTracker()

    @Test
    fun `remembers where the timer was set and the last touch`() {
        tracker.onTouch(1, 5 * min) // before any timer: nothing to remember
        tracker.onTimerStarted(1, 10 * min)
        tracker.onTouch(1, 14 * min)
        assertEquals(SleepStop(1, 10 * min, 14 * min, 40 * min, 99), tracker.onTimerFired(1, 40 * min, 99))
        assertNull("used up", tracker.onTimerFired(1, 40 * min, 99))
    }

    @Test
    fun `a big jump moves the start, a small skip doesn't`() {
        tracker.onTimerStarted(1, 10 * min)
        tracker.onSeek(1, 12 * min, 12 * min - 30_000)
        assertEquals(SleepStop(1, 10 * min, 12 * min - 30_000, 40 * min, 0), tracker.onTimerFired(1, 40 * min, 0))

        tracker.onTimerStarted(1, 10 * min)
        tracker.onSeek(1, 12 * min, 100 * min)
        assertEquals(SleepStop(1, 100 * min, 100 * min, 120 * min, 0), tracker.onTimerFired(1, 120 * min, 0))
    }

    @Test
    fun `another book starts afresh and a cancelled timer leaves nothing`() {
        tracker.onTimerStarted(1, 10 * min)
        tracker.onTouch(2, 3 * min)
        assertEquals(SleepStop(2, 3 * min, 3 * min, 20 * min, 0), tracker.onTimerFired(2, 20 * min, 0))

        tracker.onTimerStarted(1, 10 * min)
        tracker.clear()
        assertNull(tracker.onTimerFired(1, 20 * min, 0))
    }
}

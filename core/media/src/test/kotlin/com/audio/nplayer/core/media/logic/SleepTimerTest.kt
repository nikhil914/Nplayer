package com.audio.nplayer.core.media.logic

import com.audio.nplayer.core.model.SleepTimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerTest {

    private var now = 1_000_000L
    private val timer = SleepTimer { now }

    private fun advance(ms: Long) { now += ms }

    @Test
    fun `minutes timer pauses after the listening time has passed`() {
        timer.startMinutes(15)
        timer.onPlayingChanged(true)
        advance(15 * 60_000L - 1_000)
        assertFalse(timer.tick(0, 1f, fadeEnabled = false).pause)
        advance(1_000)
        val decision = timer.tick(0, 1f, fadeEnabled = false)
        assertTrue(decision.pause)
        assertEquals(null, decision.seekToGlobalMs)
        assertEquals(SleepTimerState.Off, timer.state(running = false))
    }

    @Test
    fun `countdown is frozen while paused`() {
        timer.startMinutes(5)
        timer.onPlayingChanged(true)
        advance(60_000)
        timer.onPlayingChanged(false)
        advance(30 * 60_000L) // paused for half an hour
        timer.onPlayingChanged(true)
        val state = timer.state(running = true) as SleepTimerState.Countdown
        assertEquals(4 * 60_000L, state.remainingMs)
        assertFalse(timer.tick(0, 1f, fadeEnabled = false).pause)
    }

    @Test
    fun `fade lowers the volume over the last 30 seconds only when enabled`() {
        timer.startMinutes(1)
        timer.onPlayingChanged(true)
        advance(30_000)
        assertEquals(1f, timer.tick(0, 1f, fadeEnabled = true).volume)
        advance(15_000) // 15 s left
        assertEquals(0.5f, timer.tick(0, 1f, fadeEnabled = true).volume, 0.01f)
        assertEquals(1f, timer.tick(0, 1f, fadeEnabled = false).volume)
    }

    @Test
    fun `end of chapter pauses at the boundary and parks on it`() {
        timer.startEndOfChapter(currentChapterEndMs = 600_000)
        timer.onPlayingChanged(true)
        assertFalse(timer.tick(599_000, 1f, fadeEnabled = false).pause)
        val decision = timer.tick(600_150, 1f, fadeEnabled = false)
        assertTrue(decision.pause)
        assertEquals(600_000L, decision.seekToGlobalMs)
    }

    @Test
    fun `end of chapter fade accounts for playback speed`() {
        timer.startEndOfChapter(currentChapterEndMs = 600_000)
        // 30 s of media left at 2x = 15 s of listening → half volume
        assertEquals(0.5f, timer.tick(570_000, 2f, fadeEnabled = true).volume, 0.01f)
    }

    @Test
    fun `seeking to another chapter re-arms end of chapter`() {
        timer.startEndOfChapter(currentChapterEndMs = 600_000)
        timer.rearmChapter(currentChapterEndMs = 900_000)
        assertFalse(timer.tick(650_000, 1f, fadeEnabled = false).pause)
        assertTrue(timer.tick(900_000, 1f, fadeEnabled = false).pause)
    }

    @Test
    fun `end of chapter without chapter info waits for the end of playback`() {
        timer.startEndOfChapter(currentChapterEndMs = null)
        assertFalse(timer.tick(10_000_000, 1f, fadeEnabled = true).pause)
        timer.onPlaybackEnded()
        assertEquals(SleepTimerState.Off, timer.state(running = false))
    }

    @Test
    fun `shake restarts a running timer`() {
        timer.startMinutes(10)
        timer.onPlayingChanged(true)
        advance(9 * 60_000L)
        assertFalse(timer.extend())
        assertEquals(10 * 60_000L, (timer.state(running = true) as SleepTimerState.Countdown).remainingMs)
    }

    @Test
    fun `shake shortly after the timer fired resumes, later it does nothing`() {
        timer.startMinutes(5)
        timer.onPlayingChanged(true)
        advance(5 * 60_000L)
        assertTrue(timer.tick(0, 1f, fadeEnabled = false).pause)
        advance(20_000)
        assertTrue(timer.extend())
        assertTrue(timer.isActive)

        timer.onPlayingChanged(true)
        advance(5 * 60_000L)
        assertTrue(timer.tick(0, 1f, fadeEnabled = false).pause)
        advance(SleepTimer.GRACE_MS + 1)
        assertFalse(timer.extend())
        assertFalse(timer.isActive)
    }

    @Test
    fun `ten more minutes are added to what is left`() {
        timer.startMinutes(15)
        timer.onPlayingChanged(true)
        advance(14 * 60_000L)
        assertFalse(timer.addMinutes(10))
        assertEquals(11 * 60_000L, (timer.state(running = true) as SleepTimerState.Countdown).remainingMs)

        // A paused timer doesn't lose the paused time.
        timer.onPlayingChanged(false)
        advance(60_000)
        timer.addMinutes(10)
        val state = timer.state(running = false) as SleepTimerState.Countdown
        assertEquals(21 * 60_000L, state.remainingMs)
        assertEquals(21 * 60_000L, state.totalMs)
    }

    @Test
    fun `ten more minutes replace end of chapter and resume a timer that just fired`() {
        assertFalse(timer.addMinutes(10))
        assertFalse(timer.isActive)

        timer.startEndOfChapter(60_000)
        assertFalse(timer.addMinutes(10))
        assertEquals(10 * 60_000L, (timer.state(running = true) as SleepTimerState.Countdown).remainingMs)

        advance(10 * 60_000L)
        assertTrue(timer.tick(0, 1f, fadeEnabled = false).pause)
        advance(20_000)
        assertTrue(timer.addMinutes(10))
        assertTrue(timer.isActive)
    }

    @Test
    fun `cancel stops the timer and disables shake resume`() {
        timer.startMinutes(5)
        timer.cancel()
        assertEquals(SleepTimerState.Off, timer.state(running = false))
        assertFalse(timer.extend())
        assertEquals(SleepDecision.NONE, timer.tick(0, 1f, fadeEnabled = true))
    }

    @Test
    fun `ui countdown subtracts time since the snapshot only while running`() {
        val running = SleepTimerState.Countdown(totalMs = 60_000, remainingMs = 30_000, atElapsedMs = 100, running = true)
        assertEquals(20_000L, running.remainingAt(10_100))
        assertEquals(0L, running.remainingAt(1_000_000))
        assertEquals(30_000L, running.copy(running = false).remainingAt(10_100))
    }

    @Test
    fun `shake rule needs a real jolt and debounces`() {
        val rule = ShakeRule()
        assertFalse(rule.onSample(0f, 0f, 9.8f, 0)) // resting
        assertTrue(rule.onSample(20f, 15f, 9.8f, 1_000))
        assertFalse(rule.onSample(20f, 15f, 9.8f, 1_500)) // same shake
        assertTrue(rule.onSample(20f, 15f, 9.8f, 3_000))
    }
}

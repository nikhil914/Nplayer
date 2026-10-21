package com.audio.nplayer.core.media.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoSleepRuleTest {
    private val night = 22 * 60
    private val morning = 5 * 60

    @Test
    fun `window wrapping midnight`() {
        assertTrue(AutoSleepRule.inWindow(23 * 60, night, morning))
        assertTrue(AutoSleepRule.inWindow(0, night, morning))
        assertTrue(AutoSleepRule.inWindow(4 * 60 + 59, night, morning))
        assertFalse(AutoSleepRule.inWindow(5 * 60, night, morning))
        assertFalse(AutoSleepRule.inWindow(12 * 60, night, morning))
        assertTrue(AutoSleepRule.inWindow(night, night, morning))
    }

    @Test
    fun `same-day window and full day`() {
        assertTrue(AutoSleepRule.inWindow(14 * 60, 13 * 60, 15 * 60))
        assertFalse(AutoSleepRule.inWindow(15 * 60, 13 * 60, 15 * 60))
        assertTrue(AutoSleepRule.inWindow(9 * 60, 600, 600))
    }

    @Test
    fun `starts only when enabled and no timer is running`() {
        assertTrue(AutoSleepRule.shouldStart(enabled = true, timerActive = false, nowMinute = 23 * 60, from = night, until = morning))
        assertFalse(AutoSleepRule.shouldStart(enabled = false, timerActive = false, nowMinute = 23 * 60, from = night, until = morning))
        assertFalse(AutoSleepRule.shouldStart(enabled = true, timerActive = true, nowMinute = 23 * 60, from = night, until = morning))
        assertFalse(AutoSleepRule.shouldStart(enabled = true, timerActive = false, nowMinute = 18 * 60, from = night, until = morning))
    }
}

class IntroOutroRuleTest {
    private val tenMin = 600_000L

    @Test
    fun `intro skipped only at the very start of a file`() {
        assertEquals(10_000L, IntroOutroRule.introTarget(0, tenMin, 10_000, 0))
        assertEquals(10_000L, IntroOutroRule.introTarget(1_000, tenMin, 10_000, 0))
        assertNull(IntroOutroRule.introTarget(5_000, tenMin, 10_000, 0)) // user put it there
        assertNull(IntroOutroRule.introTarget(0, tenMin, 0, 10_000))
    }

    @Test
    fun `outro jumps on only when another file follows`() {
        assertTrue(IntroOutroRule.inOutro(tenMin - 9_000, tenMin, 0, 10_000, hasNextFile = true))
        assertFalse(IntroOutroRule.inOutro(tenMin - 11_000, tenMin, 0, 10_000, hasNextFile = true))
        assertFalse(IntroOutroRule.inOutro(tenMin - 9_000, tenMin, 0, 10_000, hasNextFile = false))
    }

    @Test
    fun `short files are left alone`() {
        assertNull(IntroOutroRule.introTarget(0, 70_000, 15_000, 0))
        assertFalse(IntroOutroRule.inOutro(65_000, 70_000, 0, 15_000, hasNextFile = true))
        assertFalse(IntroOutroRule.applies(0, 10_000, 10_000)) // duration unknown
    }
}

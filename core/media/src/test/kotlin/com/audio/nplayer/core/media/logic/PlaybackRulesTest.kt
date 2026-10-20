package com.audio.nplayer.core.media.logic

import com.audio.nplayer.core.model.AutoRewindMode
import com.audio.nplayer.core.model.Chapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterNavigationTest {
    // Chapters at 0, 60 s, 100 s (e.g. spanning two files).
    private val chapters = listOf(0L, 60_000L, 100_000L).mapIndexed { i, s -> Chapter(i.toLong(), 1, 1, "c$i", 0, 1, s) }

    @Test fun `next goes to the following chapter start`() {
        assertEquals(60_000L, ChapterNavigation.nextTarget(chapters, 0))
        assertEquals(100_000L, ChapterNavigation.nextTarget(chapters, 99_999))
        assertNull(ChapterNavigation.nextTarget(chapters, 100_000))
    }

    @Test fun `previous restarts the chapter when more than 3 s in`() {
        assertEquals(60_000L, ChapterNavigation.previousTarget(chapters, 63_001))
    }

    @Test fun `previous goes to the previous chapter within the first 3 s`() {
        assertEquals(0L, ChapterNavigation.previousTarget(chapters, 62_999))
        assertEquals(60_000L, ChapterNavigation.previousTarget(chapters, 100_500))
    }

    @Test fun `previous in the first chapter restarts it`() {
        assertEquals(0L, ChapterNavigation.previousTarget(chapters, 1_000))
        assertEquals(0L, ChapterNavigation.previousTarget(emptyList(), 5_000))
    }
}

class AutoRewindTest {
    private val min = 60_000L

    @Test fun `smart tiers`() {
        assertEquals(0L, AutoRewind.rewindMs(59_999, AutoRewindMode.SMART))
        assertEquals(5_000L, AutoRewind.rewindMs(min, AutoRewindMode.SMART))
        assertEquals(5_000L, AutoRewind.rewindMs(10 * min - 1, AutoRewindMode.SMART))
        assertEquals(15_000L, AutoRewind.rewindMs(10 * min, AutoRewindMode.SMART))
        assertEquals(15_000L, AutoRewind.rewindMs(60 * min - 1, AutoRewindMode.SMART))
        assertEquals(30_000L, AutoRewind.rewindMs(60 * min, AutoRewindMode.SMART))
        assertEquals(30_000L, AutoRewind.rewindMs(48 * 60 * min, AutoRewindMode.SMART))
    }

    @Test fun `fixed and off`() {
        assertEquals(10_000L, AutoRewind.rewindMs(2_000, AutoRewindMode.FIXED, 10_000))
        assertEquals(0L, AutoRewind.rewindMs(0, AutoRewindMode.FIXED, 10_000))
        assertEquals(0L, AutoRewind.rewindMs(5 * 60 * min, AutoRewindMode.OFF))
    }

    @Test fun `never rewinds across the start of the book`() {
        assertEquals(0L, AutoRewind.resumeAt(3_000, 2 * 60 * min, AutoRewindMode.SMART))
        assertEquals(70_000L, AutoRewind.resumeAt(100_000, 2 * 60 * min, AutoRewindMode.SMART))
    }
}

class FinishedRuleTest {
    @Test fun `finished within the last 30 s`() {
        assertFalse(FinishedRule.isFinished(569_999, 600_000))
        assertTrue(FinishedRule.isFinished(570_000, 600_000))
        assertTrue(FinishedRule.isFinished(600_000, 600_000))
    }

    @Test fun `books shorter than 30 s finish as soon as they start`() {
        assertTrue(FinishedRule.isFinished(0, 20_000))
    }

    @Test fun `unknown duration never finishes`() = assertFalse(FinishedRule.isFinished(1_000_000, 0))
}

class SeekJumpAndSpeedTest {
    @Test fun `only jumps over a minute are recorded`() {
        assertFalse(SeekJumpPolicy.isLargeJump(0, 60_000))
        assertTrue(SeekJumpPolicy.isLargeJump(0, 60_001))
        assertTrue(SeekJumpPolicy.isLargeJump(200_000, 100_000))
        assertFalse(SeekJumpPolicy.isLargeJump(100_000, 70_000)) // ±30 s skips are not jumps
    }

    @Test fun `speed snaps to 0_05 steps within range`() {
        assertEquals(1.25f, Speed.normalize(1.26f), 0.0001f)
        assertEquals(0.5f, Speed.normalize(0.1f), 0.0001f)
        assertEquals(3.0f, Speed.normalize(9f), 0.0001f)
        assertEquals(1.05f, Speed.normalize(1.049f), 0.0001f)
    }

    @Test fun `remaining time accounts for speed`() {
        assertEquals(30_000L, Speed.remainingAtSpeed(60_000, 2f))
        assertEquals(60_000L, Speed.remainingAtSpeed(60_000, 1f))
    }
}

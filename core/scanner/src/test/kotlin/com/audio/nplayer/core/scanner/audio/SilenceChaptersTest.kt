package com.audio.nplayer.core.scanner.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SilenceChaptersTest {
    private val min = 60_000L

    @Test
    fun `finds runs of quiet windows longer than the minimum`() {
        val db = floatArrayOf(-20f, -70f, -70f, -70f, -20f, -70f, -20f, -70f, -70f)
        val found = SilenceDetector.find(db, windowMs = 100, offsetMs = 1_000, threshold = -45f, minMs = 200)
        assertEquals(listOf(Silence(1_100, 300), Silence(1_700, 200)), found)
    }

    @Test
    fun `threshold follows the noise floor within limits`() {
        val hissy = FloatArray(100) { if (it < 20) -50f else -20f }
        assertEquals(-35f, SilenceDetector.threshold(hissy), 0.01f)
        val digital = FloatArray(100) { if (it < 20) -100f else -20f }
        assertEquals(-60f, SilenceDetector.threshold(digital), 0.01f)
    }

    @Test
    fun `longest pauses become chapters, spaced at least the minimum apart`() {
        val total = 30 * min
        val silences = listOf(
            Silence(10 * min, 4_000), // strong
            Silence(10 * min + 30_000, 6_000), // stronger, but too close to the one above → wins instead
            Silence(20 * min, 3_000),
            Silence(5 * min, 800), // paragraph pause, ignored
            Silence(29 * min, 5_000), // too close to the end
        )
        val starts = ChapterSuggester.suggest(silences, total, minChapterMs = 3 * min)
        assertEquals(listOf(0L, 10 * min + 36_000 - 300, 20 * min + 3_000 - 300), starts)
    }

    @Test
    fun `file starts are kept and weak pauses are used when a long book has no strong ones`() {
        val total = 120 * min
        val silences = (1..5).map { Silence(it * 20 * min, 2_000) }
        val starts = ChapterSuggester.suggest(silences, total, fixedStarts = listOf(0, 60 * min), minChapterMs = 3 * min)
        assertTrue(60 * min in starts)
        assertEquals(6, starts.size) // 0, 60 min (file) + 20, 40, 80, 100 min
    }
}

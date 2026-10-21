package com.audio.nplayer.core.scanner.audio

/** A quiet stretch on the book's global timeline. */
data class Silence(val startMs: Long, val durationMs: Long) {
    val endMs: Long get() = startMs + durationMs
}

/** Finds silences in a loudness track (one dBFS value per window). */
object SilenceDetector {
    /**
     * Quiet = below a threshold set from the recording's own noise floor (10th percentile + 15 dB,
     * kept between −60 and −35 dBFS), so hiss-heavy and digitally silent files both work.
     */
    fun threshold(windowDb: FloatArray): Float {
        if (windowDb.isEmpty()) return DEFAULT_THRESHOLD_DB
        val sorted = windowDb.sortedArray()
        val floor = sorted[(sorted.size * FLOOR_PERCENTILE).toInt().coerceIn(0, sorted.size - 1)]
        return (floor + ABOVE_FLOOR_DB).coerceIn(MIN_THRESHOLD_DB, MAX_THRESHOLD_DB)
    }

    fun find(windowDb: FloatArray, windowMs: Long, offsetMs: Long, threshold: Float, minMs: Long): List<Silence> {
        val out = mutableListOf<Silence>()
        var runStart = -1
        for (i in 0..windowDb.size) {
            val quiet = i < windowDb.size && windowDb[i] < threshold
            if (quiet && runStart < 0) runStart = i
            if (!quiet && runStart >= 0) {
                val duration = (i - runStart) * windowMs
                if (duration >= minMs) out += Silence(offsetMs + runStart * windowMs, duration)
                runStart = -1
            }
        }
        return out
    }

    const val DEFAULT_THRESHOLD_DB = -45f
    private const val FLOOR_PERCENTILE = 0.10
    private const val ABOVE_FLOOR_DB = 15f
    private const val MIN_THRESHOLD_DB = -60f
    private const val MAX_THRESHOLD_DB = -35f
}

/**
 * Turns silences into suggested chapter starts. Chapter breaks in narration are the longest
 * pauses, so the longest ones win, as long as every chapter stays at least [minChapterMs] long.
 * Existing boundaries (file starts) are always kept.
 */
object ChapterSuggester {
    const val MIN_CHAPTER_MS = 3 * 60_000L
    const val STRONG_PAUSE_MS = 2_500L
    const val WEAK_PAUSE_MS = 1_800L
    /** Speech after the pause starts slightly before the measured end; begin just before it. */
    const val LEAD_IN_MS = 300L

    fun suggest(
        silences: List<Silence>,
        totalMs: Long,
        fixedStarts: List<Long> = listOf(0),
        minChapterMs: Long = MIN_CHAPTER_MS,
    ): List<Long> {
        val strong = pick(silences.filter { it.durationMs >= STRONG_PAUSE_MS }, totalMs, fixedStarts, minChapterMs)
        // A long book with almost no strong pauses was probably mastered with short gaps.
        val result = if (strong.size - fixedStarts.size < 2 && totalMs > 60 * 60_000L) {
            pick(silences.filter { it.durationMs >= WEAK_PAUSE_MS }, totalMs, fixedStarts, minChapterMs)
        } else {
            strong
        }
        return result
    }

    private fun pick(candidates: List<Silence>, totalMs: Long, fixedStarts: List<Long>, minChapterMs: Long): List<Long> {
        val starts = (fixedStarts + 0L).toSortedSet()
        candidates.sortedByDescending { it.durationMs }.forEach { s ->
            val mark = (s.endMs - LEAD_IN_MS).coerceAtLeast(s.startMs)
            val farFromOthers = starts.all { kotlin.math.abs(it - mark) >= minChapterMs }
            if (farFromOthers && totalMs - mark >= minChapterMs) starts += mark
        }
        return starts.toList()
    }
}

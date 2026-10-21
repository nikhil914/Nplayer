package com.audio.nplayer.core.transcript

import com.audio.nplayer.core.scanner.audio.PcmMath

/** Audio format handed to the recogniser. */
object TranscriptAudio {
    const val SAMPLE_RATE = 16_000
}

/** A piece of audio for one recognition request; [startMs] is on the book's global timeline. */
class SpeechChunk(val samples: ShortArray, val startMs: Long, val sampleRate: Int) {
    val durationMs: Long get() = samples.size * 1_000L / sampleRate
    val endMs: Long get() = startMs + durationMs
}

/**
 * Cuts a continuous mono stream into chunks of [minMs]..[maxMs], preferring to cut in a pause
 * (a [windowMs] window below [quietDb]) so words aren't split. Shorter chunks give finer
 * text-to-audio sync; the recogniser also works best on sentence-sized input.
 */
class SpeechChunker(
    private val sampleRate: Int,
    private val minMs: Long = 4_000,
    private val maxMs: Long = 15_000,
    private val windowMs: Long = 200,
    private val quietDb: Float = -42f,
) {
    private val window = (sampleRate * windowMs / 1_000).toInt()
    private val buffer = ArrayList<Short>()
    private var bufferStartMs = -1L

    /** Adds samples starting at [timeMs]; returns the chunks completed by them. */
    fun push(samples: ShortArray, count: Int, timeMs: Long): List<SpeechChunk> {
        if (bufferStartMs < 0) bufferStartMs = timeMs
        val out = mutableListOf<SpeechChunk>()
        for (i in 0 until count) {
            buffer += samples[i]
            val size = buffer.size
            if (size % window != 0) continue
            val ms = size * 1_000L / sampleRate
            val quiet = ms >= minMs && PcmMath.rmsDb(lastWindow(), 0, window) < quietDb
            if (quiet || ms >= maxMs) out += take()
        }
        return out
    }

    /** What's left at the end of the stream. */
    fun flush(): SpeechChunk? = if (buffer.isEmpty()) null else take()

    private fun lastWindow(): ShortArray = ShortArray(window) { buffer[buffer.size - window + it] }

    private fun take(): SpeechChunk {
        val chunk = SpeechChunk(buffer.toShortArray(), bufferStartMs, sampleRate)
        bufferStartMs += chunk.durationMs
        buffer.clear()
        return chunk
    }
}

/** Where transcription should continue so the text stays ahead of the listener. */
object TranscriptCoverage {
    /** Gaps shorter than this between segments count as covered. */
    const val TOLERANCE_MS = 1_500L

    /**
     * Given segments (start, end) sorted by start that end after [fromMs], returns the first
     * untranscribed point at or after [fromMs].
     */
    fun nextGap(segments: List<Pair<Long, Long>>, fromMs: Long): Long {
        var covered = fromMs
        for ((start, end) in segments) {
            if (start > covered + TOLERANCE_MS) break
            if (end > covered) covered = end
        }
        return covered
    }
}

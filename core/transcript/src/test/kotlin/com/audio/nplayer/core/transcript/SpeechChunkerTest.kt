package com.audio.nplayer.core.transcript

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class SpeechChunkerTest {
    private val rate = 16_000

    private fun tone(ms: Int) = ShortArray(rate * ms / 1_000) { (sin(2 * PI * 300 * it / rate) * 8_000).toInt().toShort() }
    private fun quiet(ms: Int) = ShortArray(rate * ms / 1_000)

    @Test
    fun `cuts at the first pause after the minimum length`() {
        val c = SpeechChunker(rate)
        val chunks = c.push(tone(5_000), rate * 5, 10_000) + c.push(quiet(400), rate * 4 / 10, 15_000) + c.push(tone(2_000), rate * 2, 15_400)
        assertEquals(1, chunks.size)
        assertEquals(10_000L, chunks[0].startMs)
        assertEquals(5_200L, chunks[0].durationMs) // 5 s speech + the first quiet window
        val rest = c.flush()!!
        assertEquals(15_200L, rest.startMs)
        assertEquals(2_200L, rest.durationMs)
    }

    @Test
    fun `never longer than the maximum, even without pauses`() {
        val c = SpeechChunker(rate)
        val chunks = c.push(tone(40_000), rate * 40, 0)
        assertEquals(listOf(0L, 15_000L), chunks.map { it.startMs })
        assertEquals(listOf(15_000L, 15_000L), chunks.map { it.durationMs })
    }

    @Test
    fun `coverage continues after contiguous segments and stops at a hole`() {
        val segments = listOf(0L to 5_000L, 5_500L to 12_000L, 30_000L to 40_000L)
        assertEquals(12_000L, TranscriptCoverage.nextGap(segments, 2_000))
        assertEquals(25_000L, TranscriptCoverage.nextGap(segments, 25_000))
        assertEquals(40_000L, TranscriptCoverage.nextGap(segments, 31_000))
    }
}

class TranscriptLanguagesTest {
    @Test
    fun `same language in another region counts, install beats download`() {
        assertEquals(TranscriptSupport.Ready("en-US"), TranscriptLanguages.classify("en-AE", listOf("en-US", "hi-IN"), emptyList()))
        assertEquals(TranscriptSupport.NeedsLanguagePack("hi-IN"), TranscriptLanguages.classify("hi-IN", listOf("en-US"), listOf("hi-IN")))
        assertEquals(TranscriptSupport.LanguageUnsupported("xx"), TranscriptLanguages.classify("xx", listOf("en-US"), listOf("de-DE")))
    }
}

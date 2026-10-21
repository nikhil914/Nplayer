package com.audio.nplayer.core.media

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.audio.nplayer.core.media.audio.VoiceProcessor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class VoiceProcessorTest {

    private fun processor(channels: Int = 2) = VoiceProcessor().apply {
        configure(AudioFormat(44_100, channels, C.ENCODING_PCM_16BIT))
        flush()
    }

    private fun run(p: VoiceProcessor, vararg samples: Short): ShortArray {
        val input = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.nativeOrder())
        samples.forEach { input.putShort(it) }
        input.flip()
        p.queueInput(input)
        val out = p.output
        return ShortArray(out.remaining() / 2) { out.getShort() }
    }

    @Test
    fun `empty input from the pipeline is ignored, before and after real audio`() {
        // Media3's AudioProcessingPipeline feeds AudioProcessor.EMPTY_BUFFER when it has nothing;
        // that is also a fresh processor's output buffer (crashed playback on device).
        val p = processor()
        p.queueInput(androidx.media3.common.audio.AudioProcessor.EMPTY_BUFFER)
        assertFalse(p.output.hasRemaining())
        assertArrayEquals(shortArrayOf(5, 6), run(p, 5, 6))
        p.queueInput(androidx.media3.common.audio.AudioProcessor.EMPTY_BUFFER)
        assertEquals(0, androidx.media3.common.audio.AudioProcessor.EMPTY_BUFFER.capacity())
    }

    @Test
    fun `off means samples pass through unchanged`() {
        val samples = shortArrayOf(0, 1000, -1000, 32767, -32768, 12345)
        assertArrayEquals(samples, run(processor(), *samples))
    }

    @Test
    fun `boost raises quiet speech by the chosen gain`() {
        val p = processor().apply { boostDb = 6 }
        val out = run(p, 1000, -1000)
        assertEquals(1995.0, out[0].toDouble(), 5.0) // +6 dB ≈ ×1.995
        assertEquals(-1995.0, out[1].toDouble(), 5.0)
    }

    @Test
    fun `limiter keeps boosted peaks inside full scale without hard clipping`() {
        val p = processor().apply { boostDb = 6 }
        // ×2 would be 28 000 and 32 000: both past the knee, the second past the rail.
        val out = run(p, 14000, -14000, 16000, -16000, 30000, -30000)
        assertTrue("louder input stays louder", out[2] > out[0])
        assertTrue(out[4] >= out[2])
        assertTrue("headroom kept", out.all { it in -32112..32112 })
        assertFalse("not flattened onto the rail", out[4] == Short.MAX_VALUE)
        assertEquals(-out[0].toInt(), out[1].toInt())
    }

    @Test
    fun `mono sends the average of both channels to both ears`() {
        val p = processor().apply { mono = true }
        assertArrayEquals(shortArrayOf(500, 500, -250, -250), run(p, 1000, 0, -500, 0))
    }

    @Test
    fun `mono has no effect on mono sources and settings apply on the next buffer`() {
        val p = processor(channels = 1).apply { mono = true }
        assertArrayEquals(shortArrayOf(1000, -1000), run(p, 1000, -1000))
        p.boostDb = 99
        assertEquals(VoiceProcessor.MAX_BOOST_DB, p.boostDb)
    }

    @Test
    fun `limit is linear below the knee and saturates above`() {
        assertEquals(0.5f, VoiceProcessor.limit(0.5f), 0f)
        assertTrue(VoiceProcessor.limit(3f) < 1f)
        assertEquals(-VoiceProcessor.limit(2f), VoiceProcessor.limit(-2f), 0f)
    }
}

class SkippedSilenceCounterTest {
    @Test
    fun `total keeps growing across counter resets and sample rates`() {
        val c = com.audio.nplayer.core.media.audio.SkippedSilenceCounter()
        assertEquals(0L, c.update(0, 16_000))
        assertEquals(1_000L, c.update(16_000, 16_000)) // 1 s skipped
        assertEquals(1_500L, c.update(24_000, 16_000))
        assertEquals(1_600L, c.update(4_410, 44_100)) // reset (new file at 44.1 kHz), 0.1 s
        assertEquals(2_600L, c.update(48_510, 44_100)) // then 1 s more
        assertEquals(2_600L, c.update(48_510, 44_100)) // nothing new
        assertEquals(2_600L, c.update(0, 0)) // flushed, rate unknown yet
    }
}

class EqualizerCurvesTest {
    @Test
    fun `presets shape speech and respect the device range`() {
        val curves = com.audio.nplayer.core.media.audio.EqualizerCurves
        val off = com.audio.nplayer.core.model.EqualizerPreset.OFF
        val voice = com.audio.nplayer.core.model.EqualizerPreset.VOICE_CLARITY
        val bass = com.audio.nplayer.core.model.EqualizerPreset.BASS_CUT
        assertEquals(0f, curves.gainDb(off, 60), 0f)
        assertEquals(-6f, curves.gainDb(voice, 60), 0f)
        assertEquals(4f, curves.gainDb(voice, 3_000), 0f)
        // 60 Hz band (60 000 mHz) of BASS_CUT wants −9 dB, the phone allows −15…+15 dB.
        assertEquals((-900).toShort(), curves.levelMb(bass, 60_000, -1500, 1500))
        // A device limited to ±6 dB clamps it.
        assertEquals((-600).toShort(), curves.levelMb(bass, 60_000, -600, 600))
    }
}

package com.audio.nplayer.core.scanner.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import javax.inject.Inject
import kotlin.coroutines.coroutineContext

/**
 * Decodes an audio file to mono 16-bit PCM with the platform codecs (no extra library).
 * Used for offline analysis: chapter suggestions (silences) and transcription.
 */
class PcmDecoder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: com.audio.nplayer.core.model.StreamAuth,
) {

    /**
     * Decodes [uri] from [startMs]. [onChunk] receives mono samples at [Format.sampleRate] and the
     * media time (ms) of the chunk's first sample; return false to stop early.
     */
    suspend fun decode(uri: String, startMs: Long = 0, onChunk: suspend (samples: ShortArray, count: Int, sampleRate: Int, timeMs: Long) -> Boolean) =
        withContext(Dispatchers.IO) {
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                extractor.setDataSource(context, uri.toUri(), auth.headersFor(uri).takeIf { it.isNotEmpty() })
                val track = (0 until extractor.trackCount).firstOrNull { extractor.getTrackFormat(it).mime()?.startsWith("audio/") == true }
                    ?: error("No audio track in $uri")
                extractor.selectTrack(track)
                val format = extractor.getTrackFormat(track)
                if (startMs > 0) extractor.seekTo(startMs * 1_000, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                codec = MediaCodec.createDecoderByType(format.mime()!!).apply {
                    configure(format, null, null, 0)
                    start()
                }
                pump(extractor, codec, onChunk)
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                extractor.release()
            }
        }

    private suspend fun pump(
        extractor: MediaExtractor,
        codec: MediaCodec,
        onChunk: suspend (ShortArray, Int, Int, Long) -> Boolean,
    ) {
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var channels = 1
        var rate = 0
        var float = false
        var mono = ShortArray(0)
        while (true) {
            coroutineContext.ensureActive()
            if (!inputDone) {
                val inIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                if (inIndex >= 0) {
                    val buffer = codec.getInputBuffer(inIndex)!!
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val outIndex = codec.dequeueOutputBuffer(info, TIMEOUT_US)
            when {
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val f = codec.outputFormat
                    channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                    rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    float = f.containsKey(MediaFormat.KEY_PCM_ENCODING) && f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                }
                outIndex >= 0 -> {
                    if (rate == 0) codec.outputFormat.let { f ->
                        channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    val out = codec.getOutputBuffer(outIndex)!!.order(ByteOrder.nativeOrder())
                    out.position(info.offset)
                    out.limit(info.offset + info.size)
                    val frames = info.size / (channels * if (float) 4 else 2)
                    if (mono.size < frames) mono = ShortArray(frames)
                    PcmMath.downmix(out, frames, channels, float, mono)
                    codec.releaseOutputBuffer(outIndex, false)
                    val keepGoing = frames == 0 || onChunk(mono, frames, rate, info.presentationTimeUs / 1_000)
                    if (!keepGoing || info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    }

    private fun MediaFormat.mime(): String? = getString(MediaFormat.KEY_MIME)

    private companion object {
        const val TIMEOUT_US = 10_000L
    }
}

/** Sample helpers kept free of Android types so they can be unit tested. */
object PcmMath {
    /** Interleaved 16-bit or float frames → mono 16-bit (average of channels). */
    fun downmix(buffer: java.nio.ByteBuffer, frames: Int, channels: Int, float: Boolean, out: ShortArray) {
        for (i in 0 until frames) {
            var sum = 0f
            for (c in 0 until channels) {
                sum += if (float) buffer.float * Short.MAX_VALUE else buffer.short.toFloat()
            }
            out[i] = (sum / channels).coerceIn(Short.MIN_VALUE.toFloat(), Short.MAX_VALUE.toFloat()).toInt().toShort()
        }
    }

    /** Loudness of samples in dBFS (−inf → [FLOOR_DB]). */
    fun rmsDb(samples: ShortArray, from: Int, to: Int): Float {
        if (to <= from) return FLOOR_DB
        var acc = 0.0
        for (i in from until to) {
            val v = samples[i] / 32768.0
            acc += v * v
        }
        val rms = kotlin.math.sqrt(acc / (to - from))
        return if (rms <= 0) FLOOR_DB else (20 * kotlin.math.log10(rms)).toFloat().coerceAtLeast(FLOOR_DB)
    }

    /** Linear resampling of mono samples (good enough for speech recognition input). */
    fun resample(input: ShortArray, count: Int, fromRate: Int, toRate: Int): ShortArray {
        if (fromRate == toRate) return input.copyOf(count)
        val outCount = (count.toLong() * toRate / fromRate).toInt()
        val out = ShortArray(outCount)
        val step = fromRate.toDouble() / toRate
        for (i in 0 until outCount) {
            val pos = i * step
            val j = pos.toInt()
            val frac = pos - j
            val a = input[j.coerceAtMost(count - 1)]
            val b = input[(j + 1).coerceAtMost(count - 1)]
            out[i] = (a + (b - a) * frac).toInt().toShort()
        }
        return out
    }

    const val FLOOR_DB = -100f
}

package com.audio.nplayer.core.media.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.tanh

/**
 * "Voice boost" (gain with a soft limiter, so loud passages don't crackle) and "Mono audio"
 * (every channel gets the average of all channels) on 16-bit PCM.
 *
 * Both settings are read per buffer, so toggling them is heard immediately without
 * reconfiguring or restarting playback. With boost 0 dB and mono off the samples pass unchanged.
 */
@OptIn(UnstableApi::class)
class VoiceProcessor : BaseAudioProcessor() {

    @Volatile var boostDb: Int = 0
        set(value) { field = value.coerceIn(0, MAX_BOOST_DB) }

    @Volatile var mono: Boolean = false

    /** Sample rate of the current stream (0 until configured); used to turn skipped frames into time. */
    @Volatile var sampleRate: Int = 0
        private set

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) return AudioFormat.NOT_SET // pass through
        sampleRate = inputAudioFormat.sampleRate
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        // The pipeline also calls us with the shared EMPTY_BUFFER, which is also our initial
        // output buffer: touching it would corrupt it (and "put" into itself throws).
        if (!inputBuffer.hasRemaining()) return
        val channels = inputAudioFormat.channelCount
        val bytes = inputBuffer.remaining()
        val output = replaceOutputBuffer(bytes)
        val boost = boostDb
        val mix = mono && channels > 1
        if (boost == 0 && !mix) { // nothing to do: copy as is (bit-exact)
            output.put(inputBuffer)
            output.flip()
            return
        }
        val gain = gainFor(boost)
        val frame = FloatArray(channels)
        repeat(bytes / (BYTES_PER_SAMPLE * channels)) {
            for (c in 0 until channels) frame[c] = inputBuffer.getShort() / FULL_SCALE
            val average = if (mix) frame.average().toFloat() else 0f
            for (c in 0 until channels) {
                val x = (if (mix) average else frame[c]) * gain
                output.putShort(toPcm(if (boost > 0) limit(x) else x)) // averaging alone can't exceed full scale
            }
        }
        // Copy any trailing partial frame unchanged (never happens with well-formed PCM).
        while (inputBuffer.hasRemaining()) output.put(inputBuffer.get())
        output.flip()
    }

    companion object {
        const val MAX_BOOST_DB = 12
        private const val BYTES_PER_SAMPLE = 2
        private const val FULL_SCALE = 32768f
        private const val KNEE = 0.75f
        /** Peaks approach this level (−0.2 dBFS) and never reach the rail. */
        private const val CEILING = 0.98f

        fun gainFor(db: Int): Float = 10f.pow(db / 20f)

        /** Linear below the knee; above it the level eases towards full scale instead of clipping. */
        fun limit(x: Float): Float {
            val a = abs(x)
            if (a <= KNEE) return x
            val soft = KNEE + (CEILING - KNEE) * tanh((a - KNEE) / (CEILING - KNEE))
            return if (x < 0) -soft else soft
        }

        private fun toPcm(x: Float): Short = (x * FULL_SCALE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
}

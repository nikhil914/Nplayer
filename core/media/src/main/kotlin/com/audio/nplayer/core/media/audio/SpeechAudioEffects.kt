package com.audio.nplayer.core.media.audio

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor

/**
 * The player's audio chain: [VoiceProcessor] (boost, mono) → silence skipping → speed (Sonic).
 * Owned by the playback service; exposes how much silence has been cut so far.
 */
@OptIn(UnstableApi::class)
class SpeechAudioEffects {
    val voice = VoiceProcessor()
    private val chain = DefaultAudioSink.DefaultAudioProcessorChain(arrayOf(voice), SilenceSkippingAudioProcessor(), SonicAudioProcessor())

    private val counter = SkippedSilenceCounter()

    /**
     * Total audio removed by "Skip silence" since the player was created, in ms of media time.
     * Media3 zeroes its own counter on every flush (each new file, each seek), so the service
     * calls this on its 200 ms tick and the running total survives those resets.
     */
    @Synchronized
    fun silenceSkippedMs(): Long = counter.update(chain.skippedOutputFrameCount, voice.sampleRate)

    fun renderersFactory(context: Context): DefaultRenderersFactory = object : DefaultRenderersFactory(context) {
        override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
            DefaultAudioSink.Builder(context)
                .setAudioProcessorChain(chain)
                .setEnableFloatOutput(false) // the processors work on 16-bit PCM
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .build()
    }
}

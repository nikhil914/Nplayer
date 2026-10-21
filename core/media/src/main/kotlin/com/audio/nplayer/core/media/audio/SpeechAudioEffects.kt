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

    /** Total audio removed by "Skip silence" since the player was created, in ms of media time. */
    fun silenceSkippedMs(): Long {
        val rate = voice.sampleRate
        return if (rate > 0) chain.skippedOutputFrameCount * 1_000L / rate else 0
    }

    fun renderersFactory(context: Context): DefaultRenderersFactory = object : DefaultRenderersFactory(context) {
        override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
            DefaultAudioSink.Builder(context)
                .setAudioProcessorChain(chain)
                .setEnableFloatOutput(false) // the processors work on 16-bit PCM
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .build()
    }
}

package com.audio.nplayer.core.media.service

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.audio.nplayer.core.media.audio.SpeechAudioEffects
import com.audio.nplayer.core.model.StreamAuth

/** Player configured for spoken word. */
object PlayerFactory {

    /** Previous: restart the chapter if more than this far in, otherwise go to the previous one. */
    const val RESTART_CHAPTER_THRESHOLD_MS = 3_000L
    const val SKIP_MS = 30_000L

    @OptIn(UnstableApi::class)
    fun create(
        context: Context,
        effects: SpeechAudioEffects = SpeechAudioEffects(),
        auth: StreamAuth = StreamAuth { emptyMap() },
    ): ExoPlayer = ExoPlayer.Builder(context, effects.renderersFactory(context))
        .setMediaSourceFactory(DefaultMediaSourceFactory(authorizingDataSource(context, auth)))
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                // SPEECH makes ExoPlayer pause (never duck) on transient focus loss and
                // resume afterwards; permanent loss pauses. Speech is never talked over.
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .build(),
            /* handleAudioFocus = */ true,
        )
        // Becoming-noisy is handled by BecomingNoisyHandler so it can be tested directly.
        .setHandleAudioBecomingNoisy(false)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .setSeekBackIncrementMs(SKIP_MS)
        .setSeekForwardIncrementMs(SKIP_MS)
        .setMaxSeekToPreviousPositionMs(RESTART_CHAPTER_THRESHOLD_MS)
        .build()

    /** Home-server files get their sign-in header per request; local files pass straight through. */
    @OptIn(UnstableApi::class)
    private fun authorizingDataSource(context: Context, auth: StreamAuth): DataSource.Factory =
        ResolvingDataSource.Factory(DefaultDataSource.Factory(context)) { spec ->
            val headers = auth.headersFor(spec.uri.toString())
            if (headers.isEmpty()) spec else spec.withAdditionalHeaders(headers)
        }
}

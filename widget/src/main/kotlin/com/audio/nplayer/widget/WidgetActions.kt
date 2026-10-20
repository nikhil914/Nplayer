package com.audio.nplayer.widget

import android.content.ComponentName
import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.audio.nplayer.core.media.service.PlaybackService
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Widget buttons talk to PlaybackService through a short-lived MediaController, exactly like
 * the app does, so the same audiobook rules (chapters, skip intervals, auto-rewind) apply.
 */
internal object WidgetPlayback {
    suspend fun withController(context: Context, block: (MediaController) -> Unit) = withContext(Dispatchers.Main) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controller = MediaController.Builder(context, token).buildAsync().awaitResult()
        try {
            block(controller)
            delay(SETTLE_MS) // let the commands reach the session before disconnecting
        } finally {
            controller.release()
        }
    }

    fun playPause(c: MediaController) {
        when {
            c.mediaItemCount == 0 -> {
                // Nothing loaded (fresh process): an empty search query resumes the last book.
                c.setMediaItem(MediaItem.Builder().setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery("").build()).build())
                c.prepare()
                c.play()
            }
            c.isPlaying -> c.pause()
            else -> {
                if (c.playbackState == Player.STATE_IDLE) c.prepare()
                c.play()
            }
        }
    }

    private suspend fun <T> ListenableFuture<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addListener({ runCatching { get() }.fold(cont::resume, cont::resumeWithException) }, MoreExecutors.directExecutor())
        cont.invokeOnCancellation { cancel(false) }
    }

    private const val SETTLE_MS = 500L
}

class PlayPauseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        WidgetPlayback.withController(context, WidgetPlayback::playPause)
}

class SkipBackAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        WidgetPlayback.withController(context) { it.seekBack() }
}

class SkipForwardAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        WidgetPlayback.withController(context) { it.seekForward() }
}

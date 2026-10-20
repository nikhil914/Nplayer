package com.audio.nplayer.core.media

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.audio.nplayer.core.media.MediaExtras.bookDurationMs
import com.audio.nplayer.core.media.MediaExtras.bookId
import com.audio.nplayer.core.media.MediaExtras.fileStartMs
import com.audio.nplayer.core.media.di.ApplicationScope
import com.audio.nplayer.core.media.service.PlaybackService
import com.audio.nplayer.core.media.service.await
import com.audio.nplayer.core.model.NowPlaying
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class MediaControllerPlayerConnection @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) : PlayerConnection {

    private val controller = MutableStateFlow<MediaController?>(null)

    init {
        scope.launch(Dispatchers.Main) {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            controller.value = runCatching { MediaController.Builder(context, token).buildAsync().await() }.getOrNull()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val nowPlaying: StateFlow<NowPlaying?> = controller
        .flatMapLatest { c -> c?.nowPlayingFlow() ?: flowOf(null) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Main)
        // Ticker stops 5 s after the last UI subscriber leaves: no wake-ups in the background.
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    override fun playBook(bookId: Long) = withController { c ->
        if (c.currentBookId() != bookId) {
            c.setMediaItem(MediaItem.Builder().setMediaId(MediaIds.book(bookId)).build())
        }
        c.prepareIfIdle()
        c.play()
    }

    override fun playPause() = withController { c ->
        if (c.isPlaying) {
            c.pause()
        } else {
            c.prepareIfIdle()
            c.play()
        }
    }

    override fun seekBy(deltaMs: Long) = withController { c -> seekGlobal(c, c.globalPosition() + deltaMs) }

    override fun seekToGlobal(globalMs: Long) = withController { c -> seekGlobal(c, globalMs) }

    override fun skipToNextChapter() = withController { it.seekToNextMediaItem() }

    // PlayerFactory sets maxSeekToPreviousPosition = 3 s, which gives the restart-or-previous rule.
    override fun skipToPreviousChapter() = withController { it.seekToPrevious() }

    private fun withController(block: (MediaController) -> Unit) {
        scope.launch(Dispatchers.Main) { controller.value?.let(block) }
    }

    private fun seekGlobal(c: MediaController, target: Long) {
        val total = c.currentMediaItem?.mediaMetadata?.extras.bookDurationMs()
        val clamped = if (total > 0) target.coerceIn(0, total) else target.coerceAtLeast(0)
        var index = 0
        for (i in 0 until c.mediaItemCount) {
            if (c.getMediaItemAt(i).mediaMetadata.extras.fileStartMs() <= clamped) index = i else break
        }
        val offset = clamped - c.getMediaItemAt(index).mediaMetadata.extras.fileStartMs()
        c.seekTo(index, offset)
    }

    private fun MediaController.nowPlayingFlow(): Flow<NowPlaying?> = callbackFlow {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                trySend(snapshot())
            }
        }
        addListener(listener)
        trySend(snapshot())
        val ticker = launch {
            while (true) {
                delay(TICK_MS)
                if (isPlaying) trySend(snapshot())
            }
        }
        awaitClose {
            ticker.cancel()
            removeListener(listener)
        }
    }

    private fun MediaController.snapshot(): NowPlaying? {
        val item = currentMediaItem ?: return null
        val meta = item.mediaMetadata
        val extras = meta.extras
        val bookId = extras.bookId() ?: return null
        return NowPlaying(
            bookId = bookId,
            bookTitle = meta.albumTitle?.toString() ?: meta.title?.toString().orEmpty(),
            author = meta.artist?.toString(),
            chapterTitle = meta.title?.toString(),
            chapterIndex = currentMediaItemIndex,
            chapterCount = mediaItemCount,
            coverUri = meta.artworkUri?.toString(),
            isPlaying = isPlaying,
            globalPositionMs = globalPosition(),
            totalDurationMs = extras.bookDurationMs(),
            speed = playbackParameters.speed,
        )
    }

    private fun MediaController.globalPosition(): Long =
        (currentMediaItem?.mediaMetadata?.extras.fileStartMs()) + currentPosition.coerceAtLeast(0)

    private fun MediaController.currentBookId(): Long? = currentMediaItem?.mediaMetadata?.extras.bookId()

    private fun MediaController.prepareIfIdle() {
        if (playbackState == Player.STATE_IDLE) prepare()
        if (playbackState == Player.STATE_ENDED) seekToDefaultPosition(0)
    }

    private companion object {
        const val TICK_MS = 500L
    }
}

package com.audio.nplayer.core.media

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.BookmarkDao
import com.audio.nplayer.core.database.dao.PlaybackPositionDao
import com.audio.nplayer.core.database.dao.SeekHistoryDao
import com.audio.nplayer.core.database.entity.BookmarkEntity
import com.audio.nplayer.core.database.entity.SeekHistoryEntity
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.media.MediaExtras.bookDurationMs
import com.audio.nplayer.core.media.MediaExtras.bookId
import com.audio.nplayer.core.media.MediaExtras.fileId
import com.audio.nplayer.core.media.MediaExtras.fileStartMs
import com.audio.nplayer.core.media.di.ApplicationScope
import com.audio.nplayer.core.media.logic.PlaybackErrors
import com.audio.nplayer.core.media.logic.SeekJumpPolicy
import com.audio.nplayer.core.media.logic.Speed
import com.audio.nplayer.core.media.service.PlaybackService
import com.audio.nplayer.core.media.service.await
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.NowPlaying
import com.audio.nplayer.core.model.SeekJump
import com.audio.nplayer.core.model.SleepTimerState
import com.audio.nplayer.core.model.SpeedScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class MediaControllerPlayerConnection @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val scope: CoroutineScope,
    private val bookDao: BookDao,
    private val bookmarkDao: BookmarkDao,
    private val positionDao: PlaybackPositionDao,
    private val seekHistoryDao: SeekHistoryDao,
    private val settings: SettingsRepository,
) : PlayerConnection {

    private val controller = MutableStateFlow<MediaController?>(null)
    private val _seekJumps = MutableSharedFlow<SeekJump>(extraBufferCapacity = 4)
    override val seekJumps: SharedFlow<SeekJump> = _seekJumps.asSharedFlow()

    private val _sleepTimer = MutableStateFlow<SleepTimerState>(SleepTimerState.Off)
    override val sleepTimer: StateFlow<SleepTimerState> = _sleepTimer.asStateFlow()

    /** Bumped on every connect/disconnect so a connection that finishes after a disconnect is dropped. */
    private var generation = 0
    private var connecting = false

    init {
        // Bound only while the app is on screen (or a command needs it). A controller held for the
        // whole process kept PlaybackService bound after the app was closed, so the service was never
        // destroyed and its notification could not go away.
        scope.launch(Dispatchers.Main) {
            ProcessLifecycleOwner.get().lifecycle.addObserver(
                object : DefaultLifecycleObserver {
                    override fun onStart(owner: LifecycleOwner) = connect()
                    override fun onStop(owner: LifecycleOwner) = disconnect()
                },
            )
        }
    }

    /** Main thread only. */
    private fun connect() {
        if (controller.value != null || connecting) return
        connecting = true
        val myGeneration = ++generation
        scope.launch(Dispatchers.Main) {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val listener = object : MediaController.Listener {
                override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
                    _sleepTimer.value = SleepTimerSession.fromBundle(extras)
                }
            }
            val built = runCatching { MediaController.Builder(context, token).setListener(listener).buildAsync().await() }.getOrNull()
            if (myGeneration != generation) {
                built?.release() // the app went to the background meanwhile
                return@launch
            }
            connecting = false
            built?.let { _sleepTimer.value = SleepTimerSession.fromBundle(it.sessionExtras) }
            controller.value = built
        }
    }

    /** Main thread only. */
    private fun disconnect() {
        generation++
        connecting = false
        controller.value?.release()
        controller.value = null
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val nowPlaying: StateFlow<NowPlaying?> = controller
        .flatMapLatest { c -> c?.nowPlayingFlow() ?: flowOf(null) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Main)
        // Ticker stops 5 s after the last UI subscriber leaves: no wake-ups in the background.
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    override fun playBook(bookId: Long, startGlobalMs: Long?) = withController { c ->
        if (c.currentBookId() == bookId) {
            if (startGlobalMs != null) seekGlobal(c, startGlobalMs, record = true)
        } else {
            val extras = Bundle().apply { startGlobalMs?.let { putLong(MediaExtras.START_GLOBAL_MS, it) } }
            c.setMediaItem(
                MediaItem.Builder()
                    .setMediaId(MediaIds.book(bookId))
                    .setRequestMetadata(MediaItem.RequestMetadata.Builder().setExtras(extras).build())
                    .build(),
            )
        }
        c.prepareIfIdle()
        c.play()
    }

    override fun playFromSearch(query: String) = withController { c ->
        c.setMediaItem(
            MediaItem.Builder()
                .setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery(query).build())
                .build(),
        )
        c.prepare()
        c.play()
    }

    override fun resume() = withController { c ->
        if (c.mediaItemCount == 0) {
            playFromSearch("")
        } else {
            c.prepareIfIdle()
            c.play()
        }
    }

    override fun playPause() = withController { c ->
        if (c.isPlaying) {
            c.pause()
        } else {
            c.prepareIfIdle()
            c.play()
        }
    }

    // The session's ChapterAwarePlayer maps these onto the global timeline / chapters.
    override fun skipBack() = withController { it.seekBack() }
    override fun skipForward() = withController { it.seekForward() }
    override fun skipToNextChapter() = withController { it.seekToNext() }
    override fun skipToPreviousChapter() = withController { it.seekToPrevious() }

    override fun seekToGlobal(globalMs: Long, recordJump: Boolean) = withController { c -> seekGlobal(c, globalMs, recordJump) }

    override fun undoJump(jump: SeekJump) = withController { c ->
        if (c.currentBookId() == jump.bookId) seekGlobal(c, jump.fromGlobalMs, record = false)
    }

    override fun setSpeed(speed: Float, scope: SpeedScope) = withController { c ->
        val normalized = Speed.normalize(speed)
        c.setPlaybackSpeed(normalized)
        val bookId = c.currentBookId() ?: return@withController
        this.scope.launch {
            when (scope) {
                SpeedScope.THIS_BOOK -> bookDao.setSpeed(bookId, normalized)
                SpeedScope.DEFAULT -> {
                    bookDao.setSpeed(bookId, null)
                    settings.setDefaultSpeed(normalized)
                }
            }
        }
    }

    override fun restartBook(bookId: Long) = withController { c ->
        scope.launch {
            positionDao.delete(bookId)
            bookDao.setStatus(bookId, BookStatus.IN_PROGRESS.name)
        }
        if (c.currentBookId() == bookId) {
            c.seekTo(0, 0)
            c.prepareIfIdle()
            c.play()
        } else {
            playBook(bookId, startGlobalMs = 0)
        }
    }

    override fun setRepeatChapter(enabled: Boolean) = withController {
        it.repeatMode = if (enabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    override fun setSleepTimer(minutes: Int) =
        sendSleep(SleepTimerSession.SET_MINUTES, Bundle().apply { putInt(SleepTimerSession.ARG_MINUTES, minutes) })

    override fun setSleepTimerEndOfChapter() = sendSleep(SleepTimerSession.SET_END_OF_CHAPTER)
    override fun cancelSleepTimer() = sendSleep(SleepTimerSession.CANCEL)
    override fun extendSleepTimer() = sendSleep(SleepTimerSession.EXTEND)
    override fun addSleepMinutes(minutes: Int) =
        sendSleep(SleepTimerSession.ADD_MINUTES, Bundle().apply { putInt(SleepTimerSession.ARG_MINUTES, minutes) })

    private fun sendSleep(action: String, args: Bundle = Bundle.EMPTY) = withController { c ->
        c.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
    }

    override fun addBookmark(note: String?) = withController { c ->
        val extras = c.currentMediaItem?.mediaMetadata?.extras
        val bookId = extras.bookId() ?: return@withController
        val fileId = extras.fileId() ?: return@withController
        val position = c.currentPosition.coerceAtLeast(0)
        val title = c.mediaMetadata.title?.toString()
        scope.launch {
            bookmarkDao.insert(
                BookmarkEntity(
                    bookId = bookId, fileId = fileId, positionMs = position, globalPositionMs = extras.fileStartMs() + position,
                    title = title, note = note?.takeIf { it.isNotBlank() }, createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    private fun withController(block: (MediaController) -> Unit) {
        scope.launch(Dispatchers.Main) {
            connect()
            withTimeoutOrNull(CONNECT_TIMEOUT_MS) { controller.filterNotNull().first() }?.let(block)
        }
    }

    private fun seekGlobal(c: MediaController, target: Long, record: Boolean) {
        val bookId = c.currentBookId()
        val from = c.globalPosition()
        val total = c.currentMediaItem?.mediaMetadata?.extras.bookDurationMs()
        val clamped = if (total > 0) target.coerceIn(0, total) else target.coerceAtLeast(0)
        var index = 0
        for (i in 0 until c.mediaItemCount) {
            if (c.getMediaItemAt(i).mediaMetadata.extras.fileStartMs() <= clamped) index = i else break
        }
        c.seekTo(index, clamped - c.getMediaItemAt(index).mediaMetadata.extras.fileStartMs())
        if (record && bookId != null && SeekJumpPolicy.isLargeJump(from, clamped)) {
            val jump = SeekJump(bookId, from, clamped)
            _seekJumps.tryEmit(jump)
            scope.launch {
                seekHistoryDao.record(
                    SeekHistoryEntity(bookId = bookId, fromGlobalMs = from, toGlobalMs = clamped, createdAt = System.currentTimeMillis()),
                    keep = SeekJumpPolicy.HISTORY_PER_BOOK,
                )
            }
        }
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
        val extras = item.mediaMetadata.extras
        val bookId = extras.bookId() ?: return null
        // Session-side metadata (ChapterAwarePlayer) carries the current chapter as title/track.
        val meta = mediaMetadata
        return NowPlaying(
            bookId = bookId,
            bookTitle = meta.albumTitle?.toString() ?: item.mediaMetadata.albumTitle?.toString().orEmpty(),
            author = meta.artist?.toString(),
            chapterTitle = meta.title?.toString(),
            chapterIndex = (meta.trackNumber ?: (currentMediaItemIndex + 1)) - 1,
            chapterCount = meta.totalTrackCount ?: mediaItemCount,
            coverUri = (meta.artworkUri ?: item.mediaMetadata.artworkUri)?.toString(),
            isPlaying = isPlaying,
            globalPositionMs = globalPosition(),
            totalDurationMs = extras.bookDurationMs(),
            speed = playbackParameters.speed,
            isEnded = playbackState == Player.STATE_ENDED,
            repeatChapter = repeatMode == Player.REPEAT_MODE_ONE,
            problem = playerError?.let { PlaybackErrors.classify(it.errorCode) },
        )
    }

    private fun MediaController.globalPosition(): Long =
        (currentMediaItem?.mediaMetadata?.extras.fileStartMs()) + currentPosition.coerceAtLeast(0)

    private fun MediaController.currentBookId(): Long? = currentMediaItem?.mediaMetadata?.extras.bookId()

    private fun MediaController.prepareIfIdle() {
        if (playbackState == Player.STATE_IDLE) prepare()
    }

    private companion object {
        const val TICK_MS = 500L
        const val CONNECT_TIMEOUT_MS = 10_000L
    }
}

package com.audio.nplayer.core.media.service

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.media.MediaExtras.bookId
import com.audio.nplayer.core.media.MediaExtras.savedAt
import com.audio.nplayer.core.media.R
import com.audio.nplayer.core.media.logic.AutoRewind
import com.audio.nplayer.core.media.logic.FinishedRule
import com.audio.nplayer.core.media.position.PositionStore
import com.audio.nplayer.core.media.queue.BookQueueLoader
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.PlaybackSettings
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Background playback: media notification, lock screen, Quick Settings carousel, headsets,
 * Bluetooth, Android Auto and Wear all talk to this one session.
 *
 * Audiobook rules applied here (so they hold for every controller):
 * chapter Previous/Next, ±30 s across files, per-book speed, auto-rewind on resume,
 * FINISHED in the last 30 s, stop at the end (never auto-play another book).
 * Position is saved every 5 s while playing, on pause, seek, file/chapter change, end,
 * task removal and destroy — all through PositionStore's single serial writer.
 * Nothing is started from BOOT_COMPLETED; resumption goes through onPlaybackResumption.
 */
@OptIn(UnstableApi::class)
@AndroidEntryPoint
class PlaybackService : MediaLibraryService() {

    @Inject lateinit var queueLoader: BookQueueLoader
    @Inject lateinit var positions: PositionStore
    @Inject lateinit var bookDao: BookDao
    @Inject lateinit var settingsRepository: SettingsRepository

    private lateinit var exoPlayer: ExoPlayer
    private lateinit var player: ChapterAwarePlayer
    private lateinit var noisyHandler: BecomingNoisyHandler
    private lateinit var sleepTimer: SleepTimerController
    private var session: MediaLibrarySession? = null

    private var settings = PlaybackSettings()
    private var loadedBookId: Long? = null
    /** When playback was last paused by the user (or the saved position's time after a restart). */
    private var pausedAt: Long? = null
    private val finishedBooks = mutableSetOf<Long>()

    override fun onCreate() {
        super.onCreate()
        exoPlayer = PlayerFactory.create(this)
        player = ChapterAwarePlayer(exoPlayer).apply { beforeResume = ::applyAutoRewind }
        noisyHandler = BecomingNoisyHandler(this, exoPlayer)
        player.addListener(PlayerEvents())
        sleepTimer = SleepTimerController(this, player) { session }

        session = MediaLibrarySession.Builder(this, player, LibrarySessionCallback(lifecycleScope, queueLoader, sleepTimer::onCommand))
            .setMediaButtonPreferences(skipButtons(settings))
            .apply { sessionActivity()?.let(::setSessionActivity) }
            .build()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply { setSmallIcon(R.drawable.ic_stat_playback) },
        )
        lifecycleScope.launch { settingsRepository.playbackSettings.collect(::onSettings) }
        lifecycleScope.launch { settingsRepository.sleepSettings.collect { sleepTimer.settings = it } }
        startTicker()
        restoreLastBook()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        positions.save(player)
        // Keep playing in the background if the user swiped the app away mid-book; otherwise stop.
        if (!player.playWhenReady || player.mediaItemCount == 0) pauseAllPlayersAndStopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        positions.save(player)
        noisyHandler.release()
        sleepTimer.release()
        session?.run {
            release()
            session = null
        }
        exoPlayer.release()
        super.onDestroy()
    }

    // Notification / lock screen: −N s · play/pause · +N s, N from Settings → Skip back / forward.
    private fun skipButtons(s: PlaybackSettings) = listOf(
        CommandButton.Builder(skipBackIcon(s.skipBackMs))
            .setPlayerCommand(Player.COMMAND_SEEK_BACK)
            .setDisplayName(getString(R.string.media_skip_back))
            .setSlots(CommandButton.SLOT_BACK)
            .build(),
        CommandButton.Builder(skipForwardIcon(s.skipForwardMs))
            .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
            .setDisplayName(getString(R.string.media_skip_forward))
            .setSlots(CommandButton.SLOT_FORWARD)
            .build(),
    )

    private fun skipBackIcon(ms: Long): Int = when (ms) {
        5_000L -> CommandButton.ICON_SKIP_BACK_5
        10_000L -> CommandButton.ICON_SKIP_BACK_10
        15_000L -> CommandButton.ICON_SKIP_BACK_15
        30_000L -> CommandButton.ICON_SKIP_BACK_30
        else -> CommandButton.ICON_SKIP_BACK
    }

    private fun skipForwardIcon(ms: Long): Int = when (ms) {
        5_000L -> CommandButton.ICON_SKIP_FORWARD_5
        10_000L -> CommandButton.ICON_SKIP_FORWARD_10
        15_000L -> CommandButton.ICON_SKIP_FORWARD_15
        30_000L -> CommandButton.ICON_SKIP_FORWARD_30
        else -> CommandButton.ICON_SKIP_FORWARD
    }

    private fun onSettings(new: PlaybackSettings) {
        val defaultChanged = new.defaultSpeed != settings.defaultSpeed
        val skipChanged = new.skipBackMs != settings.skipBackMs || new.skipForwardMs != settings.skipForwardMs
        settings = new
        if (skipChanged) session?.setMediaButtonPreferences(skipButtons(new))
        player.skipBackMs = new.skipBackMs
        player.skipForwardMs = new.skipForwardMs
        if (defaultChanged) loadedBookId?.let(::applyBookSpeed)
    }

    /** Cold start (app opened, process restarted): load the last book, paused, for the mini player and resume. */
    private fun restoreLastBook() {
        lifecycleScope.launch {
            val queue = queueLoader.lastPlayedBookId()?.let { queueLoader.load(it) } ?: return@launch
            // A controller (or media-button resumption) may have set something meanwhile — don't clobber it.
            if (player.mediaItemCount == 0) {
                player.setMediaItems(queue.items, queue.start.fileIndex, queue.start.positionMs)
            }
        }
    }

    /** 5×/s: repeat-chapter loop + sleep timer. Every second: chapter metadata + finished detection. Every 5 s: save. */
    private fun startTicker() {
        lifecycleScope.launch {
            var ticks = 0
            while (isActive) {
                delay(TICK_MS)
                if (!player.isPlaying) continue
                sleepTimer.tick() // before the repeat-chapter loop, so "end of chapter" still wins
                player.enforceRepeatChapter()
                if (++ticks % TICKS_PER_SECOND != 0) continue
                player.notifyChapterChange()
                checkFinished()
                if ((ticks / TICKS_PER_SECOND) % SAVE_EVERY_S == 0) positions.save(player)
            }
        }
    }

    private fun onBookLoaded(bookId: Long, item: MediaItem?) {
        loadedBookId = bookId
        pausedAt = item?.mediaMetadata?.extras.savedAt()
        lifecycleScope.launch {
            player.setChapters(bookId, queueLoader.chapters(bookId))
            applyBookSpeed(bookId)
        }
    }

    private fun applyBookSpeed(bookId: Long) {
        lifecycleScope.launch {
            val speed = queueLoader.bookSpeed(bookId) ?: settings.defaultSpeed
            if (player.currentBookId() != bookId) return@launch
            player.playbackParameters = PlaybackParameters(speed) // pitch stays 1.0 → natural voice
        }
    }

    /** Rewind a little on resume depending on how long playback was paused. */
    private fun applyAutoRewind() {
        val since = pausedAt ?: return
        pausedAt = null
        val global = player.globalPosition()
        val target = AutoRewind.resumeAt(global, System.currentTimeMillis() - since, settings.autoRewindMode, settings.fixedRewindMs)
        if (target < global) player.seekToGlobal(target)
    }

    private fun checkFinished() {
        val bookId = player.currentBookId() ?: return
        if (bookId in finishedBooks) return
        if (FinishedRule.isFinished(player.globalPosition(), player.bookDuration())) {
            finishedBooks += bookId
            lifecycleScope.launch { bookDao.setStatus(bookId, BookStatus.FINISHED.name) }
        }
    }

    private fun sessionActivity(): PendingIntent? {
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        return PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private inner class PlayerEvents : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            positions.save(player)
            sleepTimer.onIsPlayingChanged(isPlaying)
            if (isPlaying) {
                finishedBooks.clear()
                player.currentBookId()?.let(positions::markPlayed)
            } else if (!player.playWhenReady) {
                // User/noisy/permanent-focus pause (not a transient focus loss, which resumes itself).
                pausedAt = System.currentTimeMillis()
            }
        }

        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            positions.save(player)
            if (reason == Player.DISCONTINUITY_REASON_SEEK) sleepTimer.onSeek()
            player.notifyChapterChange()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            positions.save(player)
            val bookId = mediaItem?.mediaMetadata?.extras.bookId()
            if (bookId != null && bookId != loadedBookId) onBookLoaded(bookId, mediaItem)
            player.notifyChapterChange(force = true)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                // End of the book: mark finished and stop. No auto-play of another book.
                positions.save(player)
                checkFinished()
                sleepTimer.onPlaybackEnded()
            }
        }
    }

    private companion object {
        const val SAVE_EVERY_S = 5
        const val TICK_MS = 200L
        const val TICKS_PER_SECOND = 5
    }
}

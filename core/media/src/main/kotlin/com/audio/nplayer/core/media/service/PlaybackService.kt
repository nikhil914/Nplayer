package com.audio.nplayer.core.media.service

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.media.MediaExtras.bookId
import com.audio.nplayer.core.media.MediaExtras.savedAt
import com.audio.nplayer.core.media.NowPlayingSink
import com.audio.nplayer.core.media.PlaybackSnapshot
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.media3.common.C
import com.audio.nplayer.core.database.dao.BookmarkDao
import com.audio.nplayer.core.database.entity.BookmarkEntity
import com.audio.nplayer.core.media.MediaExtras.fileId
import com.audio.nplayer.core.media.MediaExtras.fileStartMs
import com.audio.nplayer.core.media.ServiceCommands
import com.audio.nplayer.core.media.SleepTimerSession
import com.audio.nplayer.core.media.logic.AutoSleepRule
import com.audio.nplayer.core.media.logic.IntroOutroRule
import com.audio.nplayer.core.model.AutomationSettings
import com.audio.nplayer.core.model.SleepSettings
import com.audio.nplayer.core.model.SleepStop
import java.time.LocalTime
import com.audio.nplayer.core.database.dao.ListeningSessionDao
import com.audio.nplayer.core.database.dao.SleepStopDao
import com.audio.nplayer.core.database.entity.ListeningSessionEntity
import com.audio.nplayer.core.database.entity.SleepStopEntity
import com.audio.nplayer.core.media.R
import com.audio.nplayer.core.media.di.ApplicationScope
import com.audio.nplayer.core.media.logic.ListeningSessionTracker
import kotlinx.coroutines.CoroutineScope
import com.audio.nplayer.core.media.audio.SpeechAudioEffects
import com.audio.nplayer.core.media.browse.BrowseLibrary
import com.audio.nplayer.core.media.logic.AutoRewind
import com.audio.nplayer.core.media.logic.FinishedRule
import com.audio.nplayer.core.media.logic.PlaybackErrors
import com.audio.nplayer.core.media.position.PositionStore
import com.audio.nplayer.core.media.queue.BookQueueLoader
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
    @Inject lateinit var browseLibrary: BrowseLibrary
    @Inject lateinit var sinks: Set<@JvmSuppressWildcards NowPlayingSink>
    @Inject lateinit var sessionDao: ListeningSessionDao
    @Inject lateinit var bookmarkDao: BookmarkDao
    @Inject lateinit var sleepStopDao: SleepStopDao
    @Inject lateinit var streamAuth: com.audio.nplayer.core.model.StreamAuth
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    private lateinit var exoPlayer: ExoPlayer
    private lateinit var player: ChapterAwarePlayer
    private lateinit var noisyHandler: BecomingNoisyHandler
    private lateinit var sleepTimer: SleepTimerController
    private val effects = SpeechAudioEffects()
    private val equalizer = com.audio.nplayer.core.media.audio.SpeechEqualizer()
    private val sessions = ListeningSessionTracker(System::currentTimeMillis, SystemClock::elapsedRealtime)
    private var session: MediaLibrarySession? = null

    private var settings = PlaybackSettings()
    private var automation = AutomationSettings()
    private var sleepSettings = SleepSettings()
    private var loadedBookId: Long? = null
    /** When playback was last paused by the user (or the saved position's time after a restart). */
    private var pausedAt: Long? = null
    private val finishedBooks = mutableSetOf<Long>()
    /** Books this service marked Missing after a playback error (un-marked when they play again). */
    private val markedMissing = mutableSetOf<Long>()
    /** Seeks the service made itself (intro, outro, repeat chapter), which don't show that anyone is awake. */
    private var ownSeeks = 0

    override fun onCreate() {
        super.onCreate()
        exoPlayer = PlayerFactory.create(this, effects, streamAuth)
        player = ChapterAwarePlayer(exoPlayer).apply { beforeResume = ::applyAutoRewind }
        noisyHandler = BecomingNoisyHandler(this, exoPlayer)
        player.addListener(PlayerEvents())
        equalizer.attach(exoPlayer.audioSessionId)
        sleepTimer = SleepTimerController(
            this, player, { session },
            onStopped = ::saveSleepStop,
            onStopUndone = { bookId -> appScope.launch { runCatching { sleepStopDao.delete(bookId) } } },
            onActiveChanged = { session?.setMediaButtonPreferences(mediaButtons()) },
        )

        session = MediaLibrarySession.Builder(this, player, LibrarySessionCallback(lifecycleScope, queueLoader, browseLibrary, packageName, { settings.allowExternalStart }, sleepTimer::onCommand, ::onServiceCommand))
            .setMediaButtonPreferences(mediaButtons())
            .apply { sessionActivity()?.let(::setSessionActivity) }
            .build()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply { setSmallIcon(R.drawable.ic_stat_playback) },
        )
        lifecycleScope.launch { settingsRepository.playbackSettings.collect(::onSettings) }
        lifecycleScope.launch {
            settingsRepository.sleepSettings.collect {
                sleepSettings = it
                sleepTimer.settings = it
            }
        }
        lifecycleScope.launch { settingsRepository.automationSettings.collect(::onAutomation) }
        startTicker()
        restoreLastBook()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        positions.save(player)
        // Keep playing in the background if the user swiped the app away mid-book; otherwise stop.
        // playWhenReady alone isn't enough: it stays true at the end of a book and after an error.
        val ongoing = player.playWhenReady && player.mediaItemCount > 0 &&
            player.playbackState != Player.STATE_ENDED && player.playbackState != Player.STATE_IDLE
        if (!ongoing) pauseAllPlayersAndStopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        positions.save(player)
        trackPosition()
        recordSession(sessions.stop(effects.silenceSkippedMs()))
        noisyHandler.release()
        sleepTimer.release()
        session?.run {
            release()
            session = null
        }
        equalizer.release()
        exoPlayer.release()
        super.onDestroy()
    }

    // Notification / lock screen: −N s · play/pause · +N s, N from Settings → Skip back / forward,
    // plus "+10 min" while a sleep timer runs and an optional Bookmark button in the expanded notification.
    private fun mediaButtons(): List<CommandButton> = skipButtons(settings) + listOfNotNull(
        stillListeningButton().takeIf { sleepTimer.isActive },
        bookmarkButton().takeIf { automation.notificationBookmark },
    )

    private fun stillListeningButton(): CommandButton {
        val minutes = SleepTimerSession.STILL_LISTENING_MINUTES
        return CommandButton.Builder(CommandButton.ICON_PLUS)
            .setSessionCommand(SessionCommand(SleepTimerSession.ADD_MINUTES, Bundle.EMPTY))
            .setDisplayName(resources.getQuantityString(R.plurals.media_add_sleep_minutes, minutes, minutes))
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()
    }

    private fun bookmarkButton() = CommandButton.Builder(CommandButton.ICON_BOOKMARK_UNFILLED)
        .setSessionCommand(ServiceCommands.commands.first())
        .setDisplayName(getString(R.string.media_add_bookmark))
        .setSlots(CommandButton.SLOT_OVERFLOW)
        .build()

    private fun skipButtons(s: PlaybackSettings) = listOf(
        CommandButton.Builder(skipBackIcon(s.skipBackMs))
            .setPlayerCommand(Player.COMMAND_SEEK_BACK)
            .setDisplayName(resources.getQuantityString(R.plurals.media_skip_back, seconds(s.skipBackMs), seconds(s.skipBackMs)))
            .setSlots(CommandButton.SLOT_BACK)
            .build(),
        CommandButton.Builder(skipForwardIcon(s.skipForwardMs))
            .setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
            .setDisplayName(resources.getQuantityString(R.plurals.media_skip_forward, seconds(s.skipForwardMs), seconds(s.skipForwardMs)))
            .setSlots(CommandButton.SLOT_FORWARD)
            .build(),
    )

    private fun seconds(ms: Long): Int = (ms / 1_000).toInt()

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
        applySound(new)
        if (skipChanged) {
            session?.setMediaButtonPreferences(mediaButtons())
            publishSnapshot()
        }
        player.skipBackMs = new.skipBackMs
        player.skipForwardMs = new.skipForwardMs
        if (defaultChanged) loadedBookId?.let(::applyBookSpeed)
    }

    private fun onAutomation(new: AutomationSettings) {
        val buttonsChanged = new.notificationBookmark != automation.notificationBookmark
        automation = new
        if (buttonsChanged) session?.setMediaButtonPreferences(mediaButtons())
    }

    private fun onServiceCommand(action: String) {
        if (action == ServiceCommands.ADD_BOOKMARK) addBookmark()
    }

    /** Notification bookmark: at the current position, titled with the chapter like the in-app one. */
    private fun addBookmark() {
        val bookId = player.currentBookId() ?: return
        val fileId = player.currentMediaItem?.mediaMetadata?.extras.fileId() ?: return
        val bookmark = BookmarkEntity(
            bookId = bookId, fileId = fileId, positionMs = player.currentPosition.coerceAtLeast(0),
            globalPositionMs = player.globalPosition(), title = player.mediaMetadata.title?.toString(),
            note = null, createdAt = System.currentTimeMillis(),
        )
        appScope.launch { runCatching { bookmarkDao.insert(bookmark) } }
        Toast.makeText(this, R.string.media_bookmark_added, Toast.LENGTH_SHORT).show()
    }

    /** Night-time playback starts the default sleep timer by itself (Settings → Sleep timer). */
    private fun maybeAutoSleep() {
        val a = automation
        val now = LocalTime.now().let { it.hour * 60 + it.minute }
        if (!AutoSleepRule.shouldStart(a.autoSleep, sleepTimer.isActive, now, a.autoSleepFromMinute, a.autoSleepUntilMinute)) return
        val minutes = sleepSettings.defaultMinutes
        sleepTimer.startMinutes(minutes)
        Toast.makeText(this, resources.getQuantityString(R.plurals.media_auto_sleep_started, minutes, minutes), Toast.LENGTH_SHORT).show()
    }

    private val introMs get() = automation.skipIntroSeconds * 1_000L
    private val outroMs get() = automation.skipOutroSeconds * 1_000L

    private fun fileDurationMs(): Long = exoPlayer.duration.takeIf { it != C.TIME_UNSET } ?: 0

    /** A file just started playing at its beginning: jump over the intro. */
    private fun skipIntro() {
        if (player.repeatMode == Player.REPEAT_MODE_ONE || sleepTimer.waitsForChapterEnd) return
        val target = IntroOutroRule.introTarget(exoPlayer.currentPosition, fileDurationMs(), introMs, outroMs) ?: return
        ownSeeks++
        exoPlayer.seekTo(target)
    }

    /** Ticker: in the last N seconds of a file that has a successor, go to the next file (past its intro). */
    private fun skipOutro() {
        if (outroMs <= 0 || player.repeatMode == Player.REPEAT_MODE_ONE || sleepTimer.waitsForChapterEnd) return
        if (!IntroOutroRule.inOutro(exoPlayer.currentPosition, fileDurationMs(), introMs, outroMs, exoPlayer.hasNextMediaItem())) return
        ownSeeks++
        exoPlayer.seekTo(exoPlayer.currentMediaItemIndex + 1, 0)
    }

    /** Sound settings apply live: the processors read them per buffer. */
    private fun applySound(s: PlaybackSettings) {
        effects.voice.boostDb = s.voiceBoostDb
        effects.voice.mono = s.monoAudio
        if (exoPlayer.skipSilenceEnabled != s.skipSilence) exoPlayer.skipSilenceEnabled = s.skipSilence
        equalizer.setPreset(s.equalizer)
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
                effects.silenceSkippedMs() // keep the skipped-silence total ahead of Media3's resets
                if (player.enforceRepeatChapter()) ownSeeks++
                skipOutro()
                if (++ticks % TICKS_PER_SECOND != 0) continue
                trackPosition()
                player.notifyChapterChange()
                checkFinished()
                val seconds = ticks / TICKS_PER_SECOND
                if (seconds % SAVE_EVERY_S == 0) positions.save(player)
                if (seconds % SINK_EVERY_S == 0) publishSnapshot()
                if (seconds % SESSION_CHECK_S == 0) recordSession(sessions.checkpoint(effects.silenceSkippedMs()))
            }
        }
    }

    private fun trackPosition() = sessions.onPosition(player.currentBookId(), player.globalPosition())

    private fun saveSleepStop(stop: SleepStop) {
        appScope.launch {
            runCatching { sleepStopDao.upsert(SleepStopEntity(stop.bookId, stop.timerStartMs, stop.lastTouchMs, stop.stoppedMs, stop.stoppedAt)) }
        }
    }

    /** Stats: each finished listening stretch is written once, outliving the service's scope. */
    private fun recordSession(session: ListeningSessionTracker.Session?) {
        session ?: return
        appScope.launch {
            runCatching {
                sessionDao.insert(
                    ListeningSessionEntity(
                        bookId = session.bookId, startedAt = session.startedAt, endedAt = session.endedAt,
                        listenedMs = session.listenedMs, silenceSkippedMs = session.silenceSkippedMs,
                        startPositionMs = session.startPositionMs, endPositionMs = session.endPositionMs,
                    ),
                )
                // Listening went on after the sleep timer stopped: the place was found.
                if (session.listenedMs >= FOUND_PLACE_MS) sleepStopDao.deleteBefore(session.bookId, session.startedAt)
            }
        }
    }

    /** Pushes the current state to the widget (and any other [NowPlayingSink]). */
    private fun publishSnapshot() {
        if (sinks.isEmpty()) return
        val snapshot = snapshot()
        lifecycleScope.launch { sinks.forEach { runCatching { it.onPlayback(snapshot) } } }
    }

    private fun snapshot(): PlaybackSnapshot? {
        val bookId = player.currentBookId() ?: return null
        val meta = player.mediaMetadata
        val total = player.bookDuration()
        return PlaybackSnapshot(
            bookId = bookId,
            bookTitle = meta.albumTitle?.toString().orEmpty(),
            author = meta.artist?.toString(),
            chapterTitle = meta.title?.toString(),
            coverUri = meta.artworkUri?.toString(),
            isPlaying = player.playWhenReady && player.playbackState != Player.STATE_ENDED,
            progress = if (total > 0) (player.globalPosition().toFloat() / total).coerceIn(0f, 1f) else 0f,
            globalPositionMs = player.globalPosition(),
            skipBackSeconds = (settings.skipBackMs / 1_000).toInt(),
            skipForwardSeconds = (settings.skipForwardMs / 1_000).toInt(),
        )
    }

    private fun onBookLoaded(bookId: Long, item: MediaItem?) {
        loadedBookId = bookId
        // Streamed books keep Wi-Fi awake while playing; local ones only need the CPU.
        val streamed = item?.localConfiguration?.uri?.scheme?.startsWith("http") == true
        exoPlayer.setWakeMode(if (streamed) C.WAKE_MODE_NETWORK else C.WAKE_MODE_LOCAL)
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
            lifecycleScope.launch { bookDao.markFinished(listOf(bookId), System.currentTimeMillis()) }
        }
    }

    private fun sessionActivity(): PendingIntent? {
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        return PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun Player.PositionInfo.globalMs(): Long = mediaItem?.mediaMetadata?.extras.fileStartMs() + positionMs.coerceAtLeast(0)

    private inner class PlayerEvents : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) sleepTimer.onTouch()
            publishSnapshot()
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) = equalizer.attach(audioSessionId)

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) = publishSnapshot()

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            positions.save(player)
            sleepTimer.onIsPlayingChanged(isPlaying)
            val skipped = effects.silenceSkippedMs()
            val bookId = player.currentBookId()
            trackPosition()
            recordSession(if (isPlaying && bookId != null) sessions.start(bookId, skipped, player.globalPosition()) else sessions.stop(skipped))
            if (isPlaying) {
                maybeAutoSleep()
                skipIntro()
                finishedBooks.clear()
                player.currentBookId()?.takeIf(markedMissing::remove)?.let { id ->
                    lifecycleScope.launch { bookDao.setMissing(listOf(id), false) } // the file is back
                }
                player.currentBookId()?.let(positions::markPlayed)
            } else if (!player.playWhenReady) {
                // User/noisy/permanent-focus pause (not a transient focus loss, which resumes itself).
                pausedAt = System.currentTimeMillis()
            }
        }

        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            positions.save(player)
            if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                sleepTimer.onSeek()
                val bookId = newPosition.mediaItem?.mediaMetadata?.extras.bookId()
                if (ownSeeks > 0) ownSeeks-- else if (bookId != null) sleepTimer.onUserSeek(bookId, oldPosition.globalMs(), newPosition.globalMs())
            }
            player.notifyChapterChange()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            positions.save(player)
            val bookId = mediaItem?.mediaMetadata?.extras.bookId()
            if (bookId != null && bookId != loadedBookId) {
                onBookLoaded(bookId, mediaItem)
                sleepTimer.onTouch()
                // Another book started while playing: close the previous book's session.
                if (player.isPlaying) recordSession(sessions.start(bookId, effects.silenceSkippedMs(), player.globalPosition()))
            }
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) skipIntro()
            player.notifyChapterChange(force = true)
        }

        /**
         * A file vanished, access was revoked or the file can't be decoded: save, stop cleanly
         * (the queue stays so Play retries), and mark the book Missing when its files are gone.
         * Never crash or loop.
         */
        override fun onPlayerError(error: PlaybackException) {
            positions.save(player)
            val problem = PlaybackErrors.classify(error.errorCode)
            val bookId = player.currentBookId() ?: return
            if (PlaybackErrors.marksBookMissing(problem) && markedMissing.add(bookId)) {
                lifecycleScope.launch { bookDao.setMissing(listOf(bookId), true) }
            }
            publishSnapshot()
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
        const val SINK_EVERY_S = 15
        const val SESSION_CHECK_S = 60
        const val FOUND_PLACE_MS = 2 * 60_000L
        const val TICK_MS = 200L
        const val TICKS_PER_SECOND = 5
    }
}

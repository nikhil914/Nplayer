package com.audio.nplayer.core.media.service

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.audio.nplayer.core.media.MediaExtras.bookId
import com.audio.nplayer.core.media.R
import com.audio.nplayer.core.media.position.PositionStore
import com.audio.nplayer.core.media.queue.BookQueueLoader
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Background playback: media-style notification, lock screen, Quick Settings carousel,
 * headsets, Bluetooth, Android Auto and Wear all talk to this one session.
 *
 * Position is saved every 5 s while playing, on pause, on seek, on file/chapter change,
 * on task removal and on destroy — all through PositionStore's single serial writer.
 * Nothing here is started from BOOT_COMPLETED; resumption after reboot goes through
 * onPlaybackResumption (system resume card / media button).
 */
@OptIn(UnstableApi::class)
@AndroidEntryPoint
class PlaybackService : MediaLibraryService() {

    @Inject lateinit var queueLoader: BookQueueLoader
    @Inject lateinit var positions: PositionStore

    private lateinit var player: ExoPlayer
    private lateinit var noisyHandler: BecomingNoisyHandler
    private var session: MediaLibrarySession? = null

    override fun onCreate() {
        super.onCreate()
        player = PlayerFactory.create(this)
        noisyHandler = BecomingNoisyHandler(this, player)
        player.addListener(SaveTriggers())

        session = MediaLibrarySession.Builder(this, player, LibrarySessionCallback(lifecycleScope, queueLoader))
            .apply { sessionActivity()?.let(::setSessionActivity) }
            .build()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply { setSmallIcon(R.drawable.ic_stat_playback) },
        )
        startPeriodicSave()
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
        session?.run {
            release()
            session = null
        }
        player.release()
        super.onDestroy()
    }

    /** Cold start (app opened, process restarted): load the last book, paused, so the mini player and resume work. */
    private fun restoreLastBook() {
        lifecycleScope.launch {
            val queue = queueLoader.lastPlayedBookId()?.let { queueLoader.load(it) } ?: return@launch
            // A controller (or media-button resumption) may have set something meanwhile — don't clobber it.
            if (player.mediaItemCount == 0) {
                player.setMediaItems(queue.items, queue.start.fileIndex, queue.start.positionMs)
            }
        }
    }

    private fun startPeriodicSave() {
        lifecycleScope.launch {
            while (isActive) {
                delay(SAVE_INTERVAL_MS)
                if (player.isPlaying) positions.save(player)
            }
        }
    }

    private fun sessionActivity(): PendingIntent? {
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        return PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private inner class SaveTriggers : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            positions.save(player)
            if (isPlaying) player.currentMediaItem?.mediaMetadata?.extras?.bookId()?.let(positions::markPlayed)
        }

        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            // Seeks, file-to-file auto transitions, skips.
            positions.save(player)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            positions.save(player)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) positions.save(player)
        }
    }

    private companion object {
        const val SAVE_INTERVAL_MS = 5_000L
    }
}

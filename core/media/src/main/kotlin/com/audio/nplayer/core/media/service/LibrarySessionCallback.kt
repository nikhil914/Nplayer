package com.audio.nplayer.core.media.service

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionResult
import com.audio.nplayer.core.media.SleepTimerSession
import com.google.common.util.concurrent.Futures
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.SessionError
import com.audio.nplayer.core.media.MediaExtras.startGlobalMs
import com.audio.nplayer.core.media.MediaIds
import com.audio.nplayer.core.media.queue.BookQueue
import com.audio.nplayer.core.media.queue.BookQueueLoader
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope

/**
 * Resolves what controllers ask for into playable queues.
 * Asking for "book:<id>" yields the book's files with the saved position, so every entry
 * point (app UI, notification resume card, Bluetooth, Android Auto) resumes the same way.
 */
@OptIn(UnstableApi::class)
internal class LibrarySessionCallback(
    private val scope: CoroutineScope,
    private val loader: BookQueueLoader,
    /** Handles the sleep-timer custom commands (see [SleepTimerSession]). */
    private val onSleepCommand: (action: String, args: Bundle) -> Unit = { _, _ -> },
) : MediaLibrarySession.Callback {

    /**
     * Media3 1.11 gives untrusted controllers read-only access by default, which silently
     * ignores play/seek. Our own UI, the system UI, Bluetooth, Android Auto and Wear must all be
     * able to control playback, so every controller gets the full default command set.
     * (M8's "Allow external devices to start playback" setting narrows this.)
     */
    override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult =
        MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
            .setAvailableSessionCommands(sessionCommands())
            .setAvailablePlayerCommands(MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS)
            .build()

    private fun sessionCommands(): SessionCommands =
        MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
            .apply { SleepTimerSession.commands.forEach(::add) }
            .build()

    override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        customCommand: SessionCommand,
        args: Bundle,
    ): ListenableFuture<SessionResult> {
        if (SleepTimerSession.commands.none { it.customAction == customCommand.customAction }) {
            return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
        }
        onSleepCommand(customCommand.customAction, args)
        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
    }

    override fun onGetLibraryRoot(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<MediaItem>> = scope.future {
        LibraryResult.ofItem(rootItem(), params)
    }

    // M8 replaces this with the Continue listening / Books / Authors / Collections tree.
    override fun onGetChildren(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
        if (parentId != MediaIds.ROOT) return@future LibraryResult.ofItemList(ImmutableList.of(), params)
        val books = loader.playableBooks()
        val from = (page * pageSize).coerceAtMost(books.size)
        LibraryResult.ofItemList(ImmutableList.copyOf(books.subList(from, (from + pageSize).coerceAtMost(books.size))), params)
    }

    override fun onGetItem(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        mediaId: String,
    ): ListenableFuture<LibraryResult<MediaItem>> = scope.future {
        val item = MediaIds.bookIdOf(mediaId)?.let { loader.bookItem(it) }
        if (item != null) LibraryResult.ofItem(item, null) else LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
    }

    override fun onSetMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<MediaItemsWithStartPosition> = scope.future {
        val request = mediaItems.singleOrNull()
        val bookId = request?.mediaId?.let(MediaIds::bookIdOf)
        val startGlobal = request?.requestMetadata?.extras.startGlobalMs()
        val queue = bookId?.let { loader.load(it, startGlobal) } ?: throw UnsupportedOperationException("Unknown media: ${mediaItems.map { it.mediaId }}")
        queue.toStartPosition()
    }

    override fun onAddMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: List<MediaItem>,
    ): ListenableFuture<List<MediaItem>> = scope.future {
        mediaItems.flatMap { item -> MediaIds.bookIdOf(item.mediaId)?.let { loader.load(it)?.items }.orEmpty() }
    }

    override fun onPlaybackResumption(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        isForPlayback: Boolean,
    ): ListenableFuture<MediaItemsWithStartPosition> = resume()

    @Deprecated("Superseded by the isForPlayback overload")
    override fun onPlaybackResumption(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
    ): ListenableFuture<MediaItemsWithStartPosition> = resume()

    private fun resume(): ListenableFuture<MediaItemsWithStartPosition> = scope.future {
        val queue = loader.lastPlayedBookId()?.let { loader.load(it) }
            ?: throw UnsupportedOperationException("Nothing to resume")
        queue.toStartPosition()
    }

    private fun BookQueue.toStartPosition() = MediaItemsWithStartPosition(items, start.fileIndex, start.positionMs)

    private fun rootItem() = MediaItem.Builder()
        .setMediaId(MediaIds.ROOT)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_AUDIO_BOOKS)
                .build(),
        )
        .build()
}

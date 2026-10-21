package com.audio.nplayer.core.media.service

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionCommands
import androidx.media3.session.SessionResult
import com.audio.nplayer.core.media.ServiceCommands
import com.audio.nplayer.core.media.SleepTimerSession
import com.google.common.util.concurrent.Futures
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.SessionError
import com.audio.nplayer.core.media.MediaExtras.startGlobalMs
import com.audio.nplayer.core.media.MediaIds
import com.audio.nplayer.core.media.browse.BrowseLibrary
import com.audio.nplayer.core.media.browse.BrowseNode
import com.audio.nplayer.core.media.browse.BrowseRules
import com.audio.nplayer.core.media.logic.ExternalStartPolicy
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
    private val browse: BrowseLibrary,
    private val ownPackage: String,
    /** Current value of Settings → "Allow external devices to start playback". */
    private val allowExternalStart: () -> Boolean = { true },
    /** Handles the sleep-timer custom commands (see [SleepTimerSession]). */
    private val onSleepCommand: (action: String, args: Bundle) -> Unit = { _, _ -> },
    /** Handles [ServiceCommands] (notification bookmark). */
    private val onServiceCommand: (action: String) -> Unit = {},
) : MediaLibrarySession.Callback {

    /**
     * Media3 1.11 gives untrusted controllers read-only access by default, which silently
     * ignores play/seek. Our own UI, the system UI, Bluetooth, Android Auto and Wear must all be
     * able to control playback, so every controller gets the full default command set.
     * Starting playback from external devices is gated in [onPlayerCommandRequest].
     */
    override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult =
        MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
            .setAvailableSessionCommands(sessionCommands())
            .setAvailablePlayerCommands(MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS)
            .build()

    private fun sessionCommands(): SessionCommands =
        MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
            .apply {
                SleepTimerSession.commands.forEach(::add)
                ServiceCommands.commands.forEach(::add)
            }
            .build()

    override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        customCommand: SessionCommand,
        args: Bundle,
    ): ListenableFuture<SessionResult> {
        val action = customCommand.customAction
        when {
            SleepTimerSession.commands.any { it.customAction == action } -> onSleepCommand(action, args)
            ServiceCommands.commands.any { it.customAction == action } -> onServiceCommand(action)
            else -> return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
        }
        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
    }

    override fun onPlayerCommandRequest(session: MediaSession, controller: MediaSession.ControllerInfo, playerCommand: Int): Int {
        if (playerCommand != Player.COMMAND_PLAY_PAUSE) return SessionResult.RESULT_SUCCESS
        val allowed = ExternalStartPolicy.allowsPlay(caller(session, controller), allowExternalStart(), session.player.playWhenReady)
        return if (allowed) SessionResult.RESULT_SUCCESS else SessionError.ERROR_PERMISSION_DENIED
    }

    private fun caller(session: MediaSession, controller: MediaSession.ControllerInfo): ExternalStartPolicy.Caller = when {
        controller.packageName == ownPackage -> ExternalStartPolicy.Caller.APP
        session.isMediaNotificationController(controller) -> ExternalStartPolicy.Caller.SYSTEM_UI
        session.isAutoCompanionController(controller) || session.isAutomotiveController(controller) -> ExternalStartPolicy.Caller.CAR_SCREEN
        else -> ExternalStartPolicy.Caller.EXTERNAL
    }

    override fun onGetLibraryRoot(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<MediaItem>> = scope.future {
        // Android Auto may ask for "recent" only (resumption on connect): offer the last book.
        if (params?.isRecent == true) {
            val last = loader.lastPlayedBookId() ?: return@future LibraryResult.ofError(SessionError.ERROR_NOT_SUPPORTED)
            return@future LibraryResult.ofItem(browse.root(), params).also { recentBookId = last }
        }
        LibraryResult.ofItem(browse.root(), params)
    }

    /** Set when a browser asked for the "recent" root; its children are just that book. */
    private var recentBookId: Long? = null

    override fun onGetChildren(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
        val items = if (params?.isRecent == true && parentId == BrowseNode.Root.id) {
            listOfNotNull(recentBookId?.let { loader.bookItem(it) })
        } else {
            browse.children(parentId) ?: return@future LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
        }
        LibraryResult.ofItemList(ImmutableList.copyOf(BrowseRules.page(items, page, pageSize)), params)
    }

    override fun onGetItem(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        mediaId: String,
    ): ListenableFuture<LibraryResult<MediaItem>> = scope.future {
        val item = MediaIds.bookIdOf(mediaId)?.let { loader.bookItem(it) } ?: browse.node(mediaId)
        if (item != null) LibraryResult.ofItem(item, null) else LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
    }

    override fun onSearch(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<Void>> = scope.future {
        session.notifySearchResultChanged(browser, query, browse.search(query).size, params)
        LibraryResult.ofVoid()
    }

    override fun onGetSearchResult(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
        LibraryResult.ofItemList(ImmutableList.copyOf(BrowseRules.page(browse.search(query), page, pageSize)), params)
    }

    override fun onSetMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<MediaItemsWithStartPosition> = scope.future {
        val request = mediaItems.singleOrNull()
        val bookId = request?.mediaId?.let(MediaIds::bookIdOf) ?: request?.let { voiceRequest(it) }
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
    ): ListenableFuture<MediaItemsWithStartPosition> {
        if (isForPlayback && !ExternalStartPolicy.allowsResumption(caller(mediaSession, controller), allowExternalStart())) {
            return Futures.immediateFailedFuture(UnsupportedOperationException("External start disabled in Settings"))
        }
        return resume()
    }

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

    /**
     * "Hey Google, play <title> on Chapter": the item carries only a search query.
     * An empty query ("play Chapter") resumes the last book.
     */
    private suspend fun voiceRequest(item: MediaItem): Long? {
        val query = item.requestMetadata.searchQuery ?: return null
        return if (query.isBlank()) loader.lastPlayedBookId() else browse.bestMatch(query)
    }

    private fun BookQueue.toStartPosition() = MediaItemsWithStartPosition(items, start.fileIndex, start.positionMs)
}

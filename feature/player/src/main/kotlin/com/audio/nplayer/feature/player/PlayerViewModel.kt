package com.audio.nplayer.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.NowPlaying
import com.audio.nplayer.core.model.SeekJump
import com.audio.nplayer.core.model.SpeedScope
import com.audio.nplayer.core.model.indexAtGlobal
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlayerUiState(
    val nowPlaying: NowPlaying? = null,
    val chapters: List<Chapter> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val currentChapterIndex: Int = -1,
) {
    val currentChapter: Chapter? get() = chapters.getOrNull(currentChapterIndex)

    /** Position inside the current chapter (falls back to the whole book if chapters aren't loaded). */
    val chapterPositionMs: Long
        get() = (nowPlaying?.globalPositionMs ?: 0) - (currentChapter?.globalStartMs ?: 0)

    val chapterDurationMs: Long get() = currentChapter?.durationMs ?: (nowPlaying?.totalDurationMs ?: 0)
}

/** Shared by the mini player and Now Playing. Talks to playback only via [PlayerConnection]. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val connection: PlayerConnection,
    private val repository: LibraryRepository,
) : ViewModel() {

    private val bookId: Flow<Long?> = connection.nowPlaying.map { it?.bookId }.distinctUntilChanged()

    val uiState: StateFlow<PlayerUiState> = combine(
        connection.nowPlaying,
        bookId.flatMapLatest { id -> id?.let(repository::observeChapters) ?: flowOf(emptyList()) },
        bookId.flatMapLatest { id -> id?.let(repository::observeBookmarks) ?: flowOf(emptyList()) },
    ) { now, chapters, bookmarks ->
        PlayerUiState(
            nowPlaying = now,
            chapters = chapters,
            bookmarks = bookmarks,
            currentChapterIndex = if (now == null) -1 else chapters.indexAtGlobal(now.globalPositionMs),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerUiState())

    val seekJumps: Flow<SeekJump> = connection.seekJumps

    fun playPause() = connection.playPause()
    fun skipBack() = connection.skipBack()
    fun skipForward() = connection.skipForward()
    fun nextChapter() = connection.skipToNextChapter()
    fun previousChapter() = connection.skipToPreviousChapter()
    fun undo(jump: SeekJump) = connection.undoJump(jump)

    /** Scrub within the current chapter (or the whole book in book mode). */
    fun seekTo(globalMs: Long) = connection.seekToGlobal(globalMs)
    fun playChapter(chapter: Chapter) = connection.seekToGlobal(chapter.globalStartMs)
    fun playBookmark(bookmark: Bookmark) = connection.seekToGlobal(bookmark.globalPositionMs)
    fun setSpeed(speed: Float, scope: SpeedScope) = connection.setSpeed(speed, scope)
    fun addBookmark(note: String? = null) = connection.addBookmark(note)
    fun setRepeatChapter(enabled: Boolean) = connection.setRepeatChapter(enabled)
    fun restart() = uiState.value.nowPlaying?.bookId?.let(connection::restartBook)

    fun updateBookmark(bookmark: Bookmark, title: String, note: String) {
        viewModelScope.launch { repository.updateBookmark(bookmark.id, title, note) }
    }

    fun deleteBookmark(bookmark: Bookmark) {
        viewModelScope.launch { repository.deleteBookmark(bookmark.id) }
    }
}

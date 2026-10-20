package com.audio.nplayer.feature.book

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.indexAtGlobal
import com.audio.nplayer.feature.book.navigation.BookDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface BookDetailUiState {
    data object Loading : BookDetailUiState
    data object NotFound : BookDetailUiState
    data class Ready(
        val book: Book,
        val chapters: List<Chapter>,
        val bookmarks: List<Bookmark>,
        /** This book is the one loaded in the player. */
        val isCurrent: Boolean,
        val isPlaying: Boolean,
        /** Highlighted chapter when this book is loaded, else -1. */
        val currentChapterIndex: Int,
        val positionMs: Long,
    ) : BookDetailUiState
}

@HiltViewModel
class BookDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: LibraryRepository,
    private val player: PlayerConnection,
) : ViewModel() {

    val bookId: Long = savedStateHandle.toRoute<BookDestination>().bookId

    val uiState: StateFlow<BookDetailUiState> = combine(
        repository.observeBook(bookId),
        repository.observeChapters(bookId),
        repository.observeBookmarks(bookId),
        player.nowPlaying,
    ) { book, chapters, bookmarks, now ->
        if (book == null) return@combine BookDetailUiState.NotFound
        val current = now?.bookId == bookId
        BookDetailUiState.Ready(
            book = book,
            chapters = chapters,
            bookmarks = bookmarks,
            isCurrent = current,
            isPlaying = current && now.isPlaying,
            currentChapterIndex = if (current) chapters.indexAtGlobal(now.globalPositionMs) else -1,
            positionMs = if (current) now.globalPositionMs else 0,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BookDetailUiState.Loading)

    fun onPlayClicked() {
        val state = uiState.value as? BookDetailUiState.Ready ?: return
        when {
            state.book.status == BookStatus.FINISHED && !state.isPlaying -> player.restartBook(bookId)
            state.isCurrent -> player.playPause()
            else -> player.playBook(bookId)
        }
    }

    /** Start from a chapter (records the jump for undo when the book is already playing). */
    fun playChapter(chapter: Chapter) = player.playBook(bookId, chapter.globalStartMs)

    fun playBookmark(bookmark: Bookmark) = player.playBook(bookId, bookmark.globalPositionMs)
}

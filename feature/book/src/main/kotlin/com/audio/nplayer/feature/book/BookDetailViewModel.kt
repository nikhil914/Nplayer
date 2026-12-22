package com.audio.nplayer.feature.book

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryActions
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.database.repository.ListeningHistory
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.CollectionSummary
import com.audio.nplayer.core.model.FinishSummary
import com.audio.nplayer.core.model.indexAtGlobal
import com.audio.nplayer.core.scanner.audio.ChapterSuggestions
import com.audio.nplayer.core.scanner.audio.SuggestState
import com.audio.nplayer.core.remote.LookupCandidate
import com.audio.nplayer.core.remote.MetadataLookup
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
        /** Latest finish; null when never finished or finished before dates were kept. */
        val finish: FinishSummary? = null,
    ) : BookDetailUiState
}

/** One-shot outcomes the screen reacts to. */
enum class BookDetailEvent { HIDDEN, PROGRESS_RESET, ADDED_TO_COLLECTION, CHAPTERS_APPLIED, DETAILS_APPLIED }

/** "Find cover & details" (Open Library). */
sealed interface LookupState {
    data object Searching : LookupState
    data class Results(val candidates: List<LookupCandidate>) : LookupState
    data object Applying : LookupState
    data object Offline : LookupState
}

/**
 * Assisted by book id so the same ViewModel serves the full-screen route and the
 * large-screen detail pane (where there is no route to read the id from).
 */
@HiltViewModel(assistedFactory = BookDetailViewModel.Factory::class)
class BookDetailViewModel @AssistedInject constructor(
    @Assisted val bookId: Long,
    repository: LibraryRepository,
    private val actions: LibraryActions,
    private val player: PlayerConnection,
    private val suggestions: ChapterSuggestions,
    private val lookup: MetadataLookup,
    history: ListeningHistory,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(bookId: Long): BookDetailViewModel
    }

    val uiState: StateFlow<BookDetailUiState> = combine(
        repository.observeBook(bookId),
        repository.observeChapters(bookId),
        repository.observeBookmarks(bookId),
        player.nowPlaying,
        history.finish(bookId),
    ) { book, chapters, bookmarks, now, finish ->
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
            finish = finish,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BookDetailUiState.Loading)

    val collections: StateFlow<List<CollectionSummary>> =
        actions.collections.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _events = MutableStateFlow<BookDetailEvent?>(null)
    val events: StateFlow<BookDetailEvent?> = _events.asStateFlow()

    fun consumeEvent() {
        _events.value = null
    }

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

    fun toggleFavorite() {
        val book = (uiState.value as? BookDetailUiState.Ready)?.book ?: return
        viewModelScope.launch { actions.setFavorite(bookId, !book.isFavorite) }
    }

    fun markFinished() = launch { actions.markFinished(listOf(bookId)) }

    fun markUnfinished() = launch { actions.markUnfinished(listOf(bookId)) }

    fun setRating(rating: Int?) = launch { actions.setRating(bookId, rating) }

    fun setReviewNote(note: String) = launch { actions.setReviewNote(bookId, note) }

    fun resetProgress() = launch {
        actions.resetProgress(listOf(bookId))
        _events.value = BookDetailEvent.PROGRESS_RESET
    }

    fun hide() = launch {
        actions.setHidden(listOf(bookId), hidden = true)
        _events.value = BookDetailEvent.HIDDEN
    }

    fun addToCollection(collectionId: Long) = launch {
        actions.addToCollection(collectionId, listOf(bookId))
        _events.value = BookDetailEvent.ADDED_TO_COLLECTION
    }

    fun createCollection(name: String) = launch {
        actions.createCollection(name, listOf(bookId))
        _events.value = BookDetailEvent.ADDED_TO_COLLECTION
    }

    /** Chapter suggestions from long pauses (runs in WorkManager, survives leaving the screen). */
    val suggestState: StateFlow<SuggestState> =
        suggestions.state(bookId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SuggestState.Idle)

    fun suggestChapters() = suggestions.start(bookId)

    fun discardSuggestions() = suggestions.cancel(bookId)

    fun applySuggestions(startsMs: List<Long>, title: (Int) -> String) = launch {
        suggestions.apply(bookId, startsMs, title)
        _events.value = BookDetailEvent.CHAPTERS_APPLIED
    }

    private val _lookup = MutableStateFlow<LookupState?>(null)
    val lookupState: StateFlow<LookupState?> = _lookup.asStateFlow()

    fun findDetails() {
        val book = (uiState.value as? BookDetailUiState.Ready)?.book ?: return
        _lookup.value = LookupState.Searching
        launch {
            _lookup.value = runCatching { LookupState.Results(lookup.search(book.title, book.author)) }.getOrElse { LookupState.Offline }
        }
    }

    fun applyDetails(candidate: LookupCandidate) {
        _lookup.value = LookupState.Applying
        launch {
            runCatching { lookup.apply(bookId, candidate) }
            _lookup.value = null
            _events.value = BookDetailEvent.DETAILS_APPLIED
        }
    }

    fun closeLookup() {
        _lookup.value = null
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}

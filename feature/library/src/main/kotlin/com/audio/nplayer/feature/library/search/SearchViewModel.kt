package com.audio.nplayer.feature.library.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryActions
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.model.BookGroup
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.ChapterHit
import com.audio.nplayer.core.model.GroupKind
import com.audio.nplayer.core.model.LibraryQuery
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchResults(
    val books: List<BookListItem> = emptyList(),
    val groups: List<BookGroup> = emptyList(),
    val chapters: List<ChapterHit> = emptyList(),
) {
    val isEmpty: Boolean get() = books.isEmpty() && groups.isEmpty() && chapters.isEmpty()
}

data class SearchUiState(
    val query: String = "",
    val recent: List<String> = emptyList(),
    /** null while the query is blank (recent searches are shown instead). */
    val results: SearchResults? = null,
    val loadedBookId: Long? = null,
    val loadedIsPlaying: Boolean = false,
)

/** Searches titles, authors, narrators, series and chapter titles; remembers recent queries. */
@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    repository: LibraryRepository,
    private val actions: LibraryActions,
    private val settings: SettingsRepository,
    private val player: PlayerConnection,
) : ViewModel() {

    private val query = savedStateHandle.getStateFlow(KEY_QUERY, "")

    private val results = combine(query.debounce(DEBOUNCE_MS).distinctUntilChanged(), repository.books) { q, books -> q to books }
        .mapLatest { (q, books) -> if (q.isBlank()) null else search(q, books) }

    private val loaded = player.nowPlaying.map { it?.bookId to (it?.isPlaying == true) }.distinctUntilChanged()

    val uiState: StateFlow<SearchUiState> = combine(query, settings.recentSearches, results, loaded) { q, recent, r, l ->
        SearchUiState(query = q, recent = recent, results = if (q.isBlank()) null else r, loadedBookId = l.first, loadedIsPlaying = l.second)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun setQuery(value: String) {
        savedStateHandle[KEY_QUERY] = value
    }

    /** Called on IME search and when a result is opened. */
    fun commitQuery() {
        val q = query.value.trim()
        if (q.isNotEmpty()) viewModelScope.launch { settings.addRecentSearch(q) }
    }

    fun clearRecent() {
        viewModelScope.launch { settings.clearRecentSearches() }
    }

    /** Undo for Clear: puts the searches back in their order (most recent first). */
    fun restoreRecent(searches: List<String>) {
        viewModelScope.launch { searches.asReversed().forEach { settings.addRecentSearch(it) } }
    }

    /** Book result play button. */
    fun playOrPause(item: BookListItem) {
        commitQuery()
        when {
            item.book.id == uiState.value.loadedBookId -> player.playPause()
            item.book.status == com.audio.nplayer.core.model.BookStatus.FINISHED -> player.restartBook(item.book.id)
            else -> player.playBook(item.book.id)
        }
    }

    fun playChapter(hit: ChapterHit) {
        commitQuery()
        player.playBook(hit.bookId, hit.globalStartMs)
    }

    private suspend fun search(q: String, books: List<BookListItem>): SearchResults {
        val matchingBooks = books.filter { LibraryQuery.matches(it.book.title, q) }
        val groups = GROUP_KINDS.flatMap { kind -> LibraryQuery.groups(books, kind).filter { LibraryQuery.matches(it.name, q) } }
        val chapters = actions.searchChapters(q.trim())
        return SearchResults(matchingBooks, groups, chapters)
    }

    companion object {
        private const val KEY_QUERY = "search_query"
        private const val DEBOUNCE_MS = 200L
        private val GROUP_KINDS = listOf(GroupKind.AUTHOR, GroupKind.NARRATOR, GroupKind.SERIES, GroupKind.GENRE)
    }
}

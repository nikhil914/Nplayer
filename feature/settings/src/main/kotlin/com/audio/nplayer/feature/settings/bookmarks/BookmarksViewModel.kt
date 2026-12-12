package com.audio.nplayer.feature.settings.bookmarks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.media.di.ApplicationScope
import com.audio.nplayer.core.model.Bookmark
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class BookmarkFilter { ALL, WITH_NOTES, THIS_BOOK }

/** One book's bookmarks, newest first. */
data class BookmarkGroup(val bookId: Long, val title: String, val author: String?, val bookmarks: List<Bookmark>)

data class BookmarksUiState(
    val loaded: Boolean = false,
    val query: String = "",
    val filter: BookmarkFilter = BookmarkFilter.ALL,
    /** Title of the loaded book; "This book" is offered only while one is loaded. */
    val loadedTitle: String? = null,
    val groups: List<BookmarkGroup> = emptyList(),
    /** All bookmarks before search and filter, so the screen can tell "none yet" from "no matches". */
    val total: Int = 0,
)

@HiltViewModel
class BookmarksViewModel @Inject constructor(
    private val library: LibraryRepository,
    private val player: PlayerConnection,
    @ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(BookmarkFilter.ALL)
    /** Deleted but still undoable; removed from the list right away and from the database on commit. */
    private val pendingDelete = MutableStateFlow<Set<Long>>(emptySet())

    private val loadedBook = player.nowPlaying.map { it?.let { n -> n.bookId to n.bookTitle } }.distinctUntilChanged()

    val uiState: StateFlow<BookmarksUiState> = combine(
        library.allBookmarks,
        library.books,
        combine(query, filter, pendingDelete) { q, f, p -> Triple(q, f, p) },
        loadedBook,
    ) { bookmarks, books, (q, f, pending), loaded ->
        val byId = books.associateBy { it.book.id }
        val visible = bookmarks.filter { it.id !in pending }
        val filter = if (f == BookmarkFilter.THIS_BOOK && loaded == null) BookmarkFilter.ALL else f
        val filtered = filterBookmarks(visible, q, filter, loaded?.first) { id -> byId[id]?.book?.title }
        BookmarksUiState(
            loaded = true,
            query = q,
            filter = filter,
            loadedTitle = loaded?.second,
            total = visible.size,
            groups = filtered.groupBy { it.bookId }.mapNotNull { (bookId, list) ->
                val book = byId[bookId]?.book ?: return@mapNotNull null
                BookmarkGroup(bookId, book.title, book.author, list.sortedByDescending { it.createdAt })
            }.sortedByDescending { g -> g.bookmarks.maxOf { it.createdAt } },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BookmarksUiState())

    fun setQuery(value: String) { query.value = value }
    fun setFilter(value: BookmarkFilter) { filter.value = value }

    fun play(bookmark: Bookmark) = player.playBook(bookmark.bookId, bookmark.globalPositionMs)

    /** Hides [id] until [commitDelete] or [undoDelete]. */
    fun delete(id: Long) = pendingDelete.update { it + id }

    fun undoDelete(id: Long) = pendingDelete.update { it - id }

    fun commitDelete(id: Long) {
        if (id !in pendingDelete.value) return
        viewModelScope.launch {
            library.deleteBookmark(id)
            pendingDelete.update { it - id }
        }
    }

    override fun onCleared() {
        // Leaving the screen with a pending delete still deletes it.
        val ids = pendingDelete.value
        if (ids.isNotEmpty()) {
            appScope.launch { ids.forEach { library.deleteBookmark(it) } }
        }
    }

    companion object {
        internal fun filterBookmarks(
            bookmarks: List<Bookmark>,
            query: String,
            filter: BookmarkFilter,
            loadedBookId: Long?,
            titleOf: (Long) -> String?,
        ): List<Bookmark> {
            val q = query.trim()
            return bookmarks.filter { b ->
                when (filter) {
                    BookmarkFilter.ALL -> true
                    BookmarkFilter.WITH_NOTES -> !b.note.isNullOrBlank()
                    BookmarkFilter.THIS_BOOK -> b.bookId == loadedBookId
                }
            }.filter { b ->
                q.isEmpty() || listOfNotNull(b.title, b.note, titleOf(b.bookId)).any { it.contains(q, ignoreCase = true) }
            }
        }
    }
}

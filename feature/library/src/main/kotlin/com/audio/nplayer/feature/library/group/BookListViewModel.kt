package com.audio.nplayer.feature.library.group

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.audio.nplayer.core.database.repository.LibraryActions
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.GroupKind
import com.audio.nplayer.core.model.LibraryQuery
import com.audio.nplayer.feature.library.navigation.BookListDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BookListUiState(
    val title: String = "",
    val books: List<BookListItem>? = null,
    val isCollection: Boolean = false,
    /** The built-in Favourites shelf (title comes from resources). */
    val isFavourites: Boolean = false,
    /** Collection was deleted → leave the screen. */
    val gone: Boolean = false,
)

/** Books of an author / narrator / series / genre, or of a collection. */
@HiltViewModel
class BookListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: LibraryRepository,
    private val actions: LibraryActions,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<BookListDestination>()
    private val collectionId: Long? = route.collectionId.takeIf { it >= 0 }
    private val favourites = route.collectionId == BookListDestination.FAVOURITES

    private val title: Flow<String?> = if (collectionId != null) actions.collectionName(collectionId) else flowOf(route.name)
    private val ids: Flow<List<Long>?> = if (collectionId != null) actions.collectionBookIds(collectionId) else flowOf(null)

    val uiState: StateFlow<BookListUiState> = combine(repository.books, title, ids) { books, name, collectionIds ->
        val list = when {
            favourites -> LibraryQuery.sort(books.filter { it.book.isFavorite }, com.audio.nplayer.core.model.LibrarySort.TITLE)
            collectionIds != null -> collectionIds.mapNotNull { id -> books.firstOrNull { it.book.id == id } }
            else -> {
                val kind = GroupKind.entries.firstOrNull { it.name == route.kind } ?: GroupKind.AUTHOR
                LibraryQuery.booksIn(books, kind, route.name)
            }
        }
        BookListUiState(title = name.orEmpty(), books = list, isCollection = collectionId != null, isFavourites = favourites, gone = collectionId != null && name == null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BookListUiState(title = route.name))

    fun rename(name: String) {
        val id = collectionId ?: return
        if (name.isNotBlank()) viewModelScope.launch { actions.renameCollection(id, name) }
    }

    fun deleteCollection() {
        val id = collectionId ?: return
        viewModelScope.launch { actions.deleteCollection(id) }
    }

    fun removeFromCollection(bookId: Long) {
        val id = collectionId ?: return
        viewModelScope.launch { actions.removeFromCollection(id, listOf(bookId)) }
    }
}

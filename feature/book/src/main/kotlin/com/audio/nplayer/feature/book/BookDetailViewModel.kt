package com.audio.nplayer.feature.book

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.model.Book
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
    data class Ready(val book: Book, val isCurrent: Boolean, val isPlaying: Boolean) : BookDetailUiState
}

@HiltViewModel
class BookDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: LibraryRepository,
    private val player: PlayerConnection,
) : ViewModel() {

    val bookId: Long = savedStateHandle.toRoute<BookDestination>().bookId

    val uiState: StateFlow<BookDetailUiState> = combine(repository.observeBook(bookId), player.nowPlaying) { book, now ->
        if (book == null) {
            BookDetailUiState.NotFound
        } else {
            val current = now?.bookId == bookId
            BookDetailUiState.Ready(book, isCurrent = current, isPlaying = current && now.isPlaying)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BookDetailUiState.Loading)

    fun onPlayClicked() {
        val state = uiState.value as? BookDetailUiState.Ready ?: return
        if (state.isCurrent) player.playPause() else player.playBook(bookId)
    }
}

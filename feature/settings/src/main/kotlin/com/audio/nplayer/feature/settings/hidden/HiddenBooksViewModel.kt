package com.audio.nplayer.feature.settings.hidden

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryActions
import com.audio.nplayer.core.model.Book
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Books the user hid from the library; unhiding brings them back with their progress. */
@HiltViewModel
class HiddenBooksViewModel @Inject constructor(private val actions: LibraryActions) : ViewModel() {

    val books: StateFlow<List<Book>?> = actions.hiddenBooks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun unhide(bookId: Long) {
        viewModelScope.launch { actions.setHidden(listOf(bookId), hidden = false) }
    }
}

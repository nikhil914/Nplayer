package com.audio.nplayer.feature.book

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.navigation.toRoute
import com.audio.nplayer.feature.book.navigation.BookDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class BookDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    /** Type-safe route argument. Book loading from Room arrives in M2/M6. */
    val bookId: Long = savedStateHandle.toRoute<BookDestination>().bookId
}

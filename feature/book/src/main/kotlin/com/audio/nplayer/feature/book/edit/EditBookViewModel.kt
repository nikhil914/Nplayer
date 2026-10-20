package com.audio.nplayer.feature.book.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.audio.nplayer.core.database.repository.LibraryActions
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookDetailsEdit
import com.audio.nplayer.core.scanner.BookFilesManager
import com.audio.nplayer.feature.book.navigation.EditBookDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Text fields of the edit form. */
data class EditFields(
    val title: String = "",
    val author: String = "",
    val narrator: String = "",
    val series: String = "",
    val seriesIndex: String = "",
) {
    val isValid: Boolean get() = title.isNotBlank() && (seriesIndex.isBlank() || seriesIndex.toFloatOrNull() != null)
}

data class EditBookUiState(
    val loaded: Boolean = false,
    val fields: EditFields = EditFields(),
    /** Cover shown: the picked image if any, else the current one. */
    val coverUri: String? = null,
    val coverTitle: String = "",
    val folderImages: List<String> = emptyList(),
    val saving: Boolean = false,
    val saved: Boolean = false,
)

/** Edits title/author/narrator/series and the cover. Form state survives process death. */
@HiltViewModel
class EditBookViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: LibraryRepository,
    private val actions: LibraryActions,
    private val files: BookFilesManager,
) : ViewModel() {

    private val bookId = savedStateHandle.toRoute<EditBookDestination>().bookId
    private val fields = MutableStateFlow(readFields())
    private val pickedCover = savedStateHandle.getStateFlow<String?>(KEY_PICKED_COVER, null)
    private val book = MutableStateFlow<Book?>(null)
    private val folderImages = MutableStateFlow<List<String>>(emptyList())
    private val progress = MutableStateFlow(Progress.IDLE)

    private enum class Progress { IDLE, SAVING, SAVED }

    val uiState: StateFlow<EditBookUiState> = combine(book, fields, pickedCover, folderImages, progress) { b, f, picked, images, p ->
        EditBookUiState(
            loaded = b != null,
            fields = f,
            coverUri = picked ?: b?.coverUri,
            coverTitle = b?.title.orEmpty(),
            folderImages = images,
            saving = p == Progress.SAVING,
            saved = p == Progress.SAVED,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EditBookUiState())

    init {
        viewModelScope.launch {
            val current = repository.observeBook(bookId).first() ?: return@launch
            if (savedStateHandle.get<Boolean>(KEY_LOADED) != true) {
                setFields(current.toFields())
                savedStateHandle[KEY_LOADED] = true
            }
            book.value = current
            folderImages.value = files.folderImages(bookId)
        }
    }

    fun update(transform: (EditFields) -> EditFields) = setFields(transform(fields.value))

    fun pickCover(uri: String) {
        savedStateHandle[KEY_PICKED_COVER] = uri
    }

    fun save() {
        val f = fields.value
        if (!f.isValid || progress.value != Progress.IDLE) return
        progress.value = Progress.SAVING
        viewModelScope.launch {
            val cover = pickedCover.value?.let { files.importCover(bookId, it) }
            actions.updateDetails(
                bookId,
                BookDetailsEdit(
                    title = f.title,
                    author = f.author,
                    narrator = f.narrator,
                    series = f.series,
                    seriesIndex = f.seriesIndex.toFloatOrNull(),
                    coverUri = cover ?: book.value?.coverUri,
                    coverChanged = cover != null,
                ),
            )
            progress.value = Progress.SAVED
        }
    }

    private fun setFields(f: EditFields) {
        fields.value = f
        savedStateHandle[F_TITLE] = f.title
        savedStateHandle[F_AUTHOR] = f.author
        savedStateHandle[F_NARRATOR] = f.narrator
        savedStateHandle[F_SERIES] = f.series
        savedStateHandle[F_INDEX] = f.seriesIndex
    }

    private fun readFields() = EditFields(
        title = savedStateHandle[F_TITLE] ?: "",
        author = savedStateHandle[F_AUTHOR] ?: "",
        narrator = savedStateHandle[F_NARRATOR] ?: "",
        series = savedStateHandle[F_SERIES] ?: "",
        seriesIndex = savedStateHandle[F_INDEX] ?: "",
    )

    private companion object {
        const val KEY_LOADED = "edit_loaded"
        const val KEY_PICKED_COVER = "edit_picked_cover"
        const val F_TITLE = "edit_title"
        const val F_AUTHOR = "edit_author"
        const val F_NARRATOR = "edit_narrator"
        const val F_SERIES = "edit_series"
        const val F_INDEX = "edit_series_index"
    }
}

internal fun Book.toFields() = EditFields(
    title = title,
    author = author.orEmpty(),
    narrator = narrator.orEmpty(),
    series = series.orEmpty(),
    seriesIndex = seriesIndex?.let { if (it % 1f == 0f) it.toInt().toString() else it.toString() }.orEmpty(),
)

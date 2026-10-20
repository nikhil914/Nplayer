package com.audio.nplayer.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.audio.nplayer.core.model.LibraryTab
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class LibraryUiState(
    /** Visible tabs in user order (Settings → Manage tabs, M7). */
    val tabs: List<LibraryTab> = LibraryTab.Default,
    val selectedTab: LibraryTab = LibraryTab.BOOKS,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LibraryUiState(selectedTab = savedStateHandle.get<String>(KEY_TAB)?.let(LibraryTab::valueOf) ?: LibraryTab.BOOKS),
    )
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    fun selectTab(tab: LibraryTab) {
        savedStateHandle[KEY_TAB] = tab.name
        _uiState.update { it.copy(selectedTab = tab) }
    }

    private companion object {
        const val KEY_TAB = "library_selected_tab"
    }
}

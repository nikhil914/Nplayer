package com.audio.nplayer.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.LibraryTab
import com.audio.nplayer.core.scanner.LibraryRootsManager
import com.audio.nplayer.core.scanner.LibraryScanner
import com.audio.nplayer.core.scanner.ScanState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibraryUiState(
    /** Visible tabs in user order (Settings → Manage tabs, M7). */
    val tabs: List<LibraryTab> = LibraryTab.Default,
    val selectedTab: LibraryTab = LibraryTab.BOOKS,
    /** null until the first database emission (avoids flashing the empty state). */
    val books: List<BookListItem>? = null,
    val scan: ScanState = ScanState.Idle,
    val hasRoots: Boolean = false,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    repository: LibraryRepository,
    private val scanner: LibraryScanner,
    private val rootsManager: LibraryRootsManager,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(
        savedStateHandle.get<String>(KEY_TAB)?.let { name -> LibraryTab.entries.firstOrNull { it.name == name } } ?: LibraryTab.BOOKS,
    )

    val uiState: StateFlow<LibraryUiState> = combine(
        selectedTab,
        repository.books,
        scanner.state,
        repository.roots,
    ) { tab, books, scan, roots ->
        LibraryUiState(selectedTab = tab, books = books, scan = scan, hasRoots = roots.isNotEmpty())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState(selectedTab = selectedTab.value))

    fun selectTab(tab: LibraryTab) {
        savedStateHandle[KEY_TAB] = tab.name
        selectedTab.value = tab
    }

    fun addFolder(treeUri: String) {
        viewModelScope.launch { rootsManager.addFolder(treeUri) }
    }

    fun rescan() = scanner.requestScan(full = false)

    private companion object {
        const val KEY_TAB = "library_selected_tab"
    }
}

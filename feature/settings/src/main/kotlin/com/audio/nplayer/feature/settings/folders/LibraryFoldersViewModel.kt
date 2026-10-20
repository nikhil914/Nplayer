package com.audio.nplayer.feature.settings.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.model.LibraryRoot
import com.audio.nplayer.core.model.LibraryRootType
import com.audio.nplayer.core.scanner.LibraryRootsManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibraryFoldersUiState(
    val folders: List<LibraryRoot> = emptyList(),
    val deviceStorage: LibraryRoot? = null,
    val permissionDenied: Boolean = false,
)

@HiltViewModel
class LibraryFoldersViewModel @Inject constructor(
    repository: LibraryRepository,
    private val rootsManager: LibraryRootsManager,
) : ViewModel() {

    private val permissionDenied = MutableStateFlow(false)

    val uiState: StateFlow<LibraryFoldersUiState> = combine(repository.roots, permissionDenied) { roots, denied ->
        LibraryFoldersUiState(
            folders = roots.filter { it.type == LibraryRootType.SAF_TREE },
            deviceStorage = roots.firstOrNull { it.type == LibraryRootType.MEDIASTORE },
            permissionDenied = denied,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryFoldersUiState())

    val deviceStoragePermission: String get() = rootsManager.deviceStoragePermission

    /** Also used to reconnect: picking the same folder again restores access. */
    fun addFolder(treeUri: String) {
        viewModelScope.launch { rootsManager.addFolder(treeUri) }
    }

    fun remove(root: LibraryRoot) {
        viewModelScope.launch { rootsManager.remove(root) }
    }

    fun onDeviceStoragePermission(granted: Boolean) {
        permissionDenied.value = !granted
        if (granted) viewModelScope.launch { rootsManager.enableDeviceStorage() }
    }

    fun disableDeviceStorage() {
        uiState.value.deviceStorage?.let(::remove)
    }
}

package com.audio.nplayer.feature.library.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.scanner.LibraryRootsManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val rootsManager: LibraryRootsManager,
) : ViewModel() {

    private val _storageDenied = MutableStateFlow(false)
    val storageDenied: StateFlow<Boolean> = _storageDenied.asStateFlow()

    /** Runtime permission for "Scan device storage" (READ_MEDIA_AUDIO / READ_EXTERNAL_STORAGE). */
    val deviceStoragePermission: String get() = rootsManager.deviceStoragePermission

    fun onFolderPicked(treeUri: String, onDone: () -> Unit) {
        viewModelScope.launch {
            if (rootsManager.addFolder(treeUri)) finish(onDone)
        }
    }

    fun onStoragePermissionResult(granted: Boolean, onDone: () -> Unit) {
        _storageDenied.value = !granted
        if (!granted) return
        viewModelScope.launch {
            rootsManager.enableDeviceStorage()
            finish(onDone)
        }
    }

    private suspend fun finish(onDone: () -> Unit) {
        settingsRepository.setOnboardingCompleted(true)
        onDone()
    }
}

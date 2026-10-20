package com.audio.nplayer.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.model.DisplaySettings
import com.audio.nplayer.core.model.ThemeMode
import com.audio.nplayer.core.scanner.LibraryScanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val scanner: LibraryScanner,
) : ViewModel() {

    fun rescan() = scanner.requestScan(full = false)

    val display: StateFlow<DisplaySettings> = settings.displaySettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DisplaySettings())

    fun setThemeMode(mode: ThemeMode) = launchEdit { settings.setThemeMode(mode) }
    fun setTrueBlack(enabled: Boolean) = launchEdit { settings.setTrueBlack(enabled) }
    fun setDynamicColor(enabled: Boolean) = launchEdit { settings.setDynamicColor(enabled) }

    private fun launchEdit(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}

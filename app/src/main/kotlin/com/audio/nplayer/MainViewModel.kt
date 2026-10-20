package com.audio.nplayer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.model.DisplaySettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface MainUiState {
    /** Settings not read yet — keep the system splash on screen. */
    data object Loading : MainUiState
    data class Ready(val display: DisplaySettings, val onboardingCompleted: Boolean) : MainUiState
}

@HiltViewModel
class MainViewModel @Inject constructor(
    settings: SettingsRepository,
) : ViewModel() {
    val uiState: StateFlow<MainUiState> =
        combine(settings.displaySettings, settings.onboardingCompleted) { display, onboarded ->
            MainUiState.Ready(display, onboarded)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState.Loading)
}

package com.audio.nplayer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.model.DisplaySettings
import com.audio.nplayer.core.remote.RemoteLibrary
import kotlinx.coroutines.flow.map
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

/** What an incoming intent asks for (voice search, launcher shortcut). */
sealed interface LaunchAction {
    data class PlayFromSearch(val query: String) : LaunchAction
    data object Resume : LaunchAction
}

@HiltViewModel
class MainViewModel @Inject constructor(
    settings: SettingsRepository,
    private val player: PlayerConnection,
    remote: RemoteLibrary,
) : ViewModel() {
    /** A home server's last sync failed: dot on the You tab (N8). */
    val youNeedsAttention: StateFlow<Boolean> = remote.serverList
        .map { servers -> servers.any { it.lastError != null } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val uiState: StateFlow<MainUiState> =
        combine(settings.displaySettings, settings.onboardingCompleted) { display, onboarded ->
            MainUiState.Ready(display, onboarded)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState.Loading)

    val nowPlayingTitle = player.nowPlaying

    fun handle(action: LaunchAction) = when (action) {
        is LaunchAction.PlayFromSearch -> player.playFromSearch(action.query)
        LaunchAction.Resume -> player.resume()
    }
}

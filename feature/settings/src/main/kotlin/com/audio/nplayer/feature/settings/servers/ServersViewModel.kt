package com.audio.nplayer.feature.settings.servers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.model.LibraryRootType
import com.audio.nplayer.core.remote.AddServerResult
import com.audio.nplayer.core.remote.RemoteLibrary
import com.audio.nplayer.core.remote.RemoteSync
import com.audio.nplayer.core.remote.ServerSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Add-server dialog state. */
sealed interface SignInState {
    data object Idle : SignInState
    data object Working : SignInState
    data object Done : SignInState
    data class Error(val result: AddServerResult) : SignInState
}

@HiltViewModel
class ServersViewModel @Inject constructor(
    private val library: RemoteLibrary,
    private val sync: RemoteSync,
) : ViewModel() {

    val servers: StateFlow<List<ServerSummary>> = library.serverList.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val syncing: StateFlow<Boolean> = sync.isSyncing.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _signIn = MutableStateFlow<SignInState>(SignInState.Idle)
    val signIn: StateFlow<SignInState> = _signIn.asStateFlow()

    fun addServer(type: LibraryRootType, url: String, user: String, password: String) {
        _signIn.value = SignInState.Working
        viewModelScope.launch {
            val result = library.addServer(type, url, user, password)
            _signIn.value = if (result == AddServerResult.Added) SignInState.Done else SignInState.Error(result)
            if (result == AddServerResult.Added) sync.syncNow()
        }
    }

    fun resetSignIn() {
        _signIn.value = SignInState.Idle
    }

    fun syncNow() = sync.syncNow()

    fun remove(server: ServerSummary) {
        viewModelScope.launch { library.removeServer(server.id) }
    }
}

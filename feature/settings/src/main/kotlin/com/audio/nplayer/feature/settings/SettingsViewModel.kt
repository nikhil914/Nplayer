package com.audio.nplayer.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.model.AutoRewindMode
import com.audio.nplayer.core.model.DisplaySettings
import com.audio.nplayer.core.model.PlaybackSettings
import com.audio.nplayer.core.model.SleepSettings
import com.audio.nplayer.core.model.ThemeMode
import com.audio.nplayer.core.scanner.LibraryScanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val display: DisplaySettings = DisplaySettings(),
    val playback: PlaybackSettings = PlaybackSettings(),
    val sleep: SleepSettings = SleepSettings(),
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val scanner: LibraryScanner,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> =
        combine(settings.displaySettings, settings.playbackSettings, settings.sleepSettings, ::SettingsUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun rescan() = scanner.requestScan(full = false)

    fun setThemeMode(mode: ThemeMode) = launchEdit { settings.setThemeMode(mode) }
    fun setTrueBlack(enabled: Boolean) = launchEdit { settings.setTrueBlack(enabled) }
    fun setDynamicColor(enabled: Boolean) = launchEdit { settings.setDynamicColor(enabled) }

    fun setDefaultSpeed(speed: Float) = launchEdit { settings.setDefaultSpeed(speed) }

    fun setSkipBack(ms: Long) = launchEdit {
        settings.setSkipIntervals(ms, settings.playbackSettings.first().skipForwardMs)
    }

    fun setSkipForward(ms: Long) = launchEdit {
        settings.setSkipIntervals(settings.playbackSettings.first().skipBackMs, ms)
    }

    fun setAutoRewind(option: RewindOption) = launchEdit { settings.setAutoRewind(option.mode, option.fixedMs) }

    fun setSleepDefault(minutes: Int) = updateSleep { it.copy(defaultMinutes = minutes) }
    fun setSleepFade(enabled: Boolean) = updateSleep { it.copy(fadeOut = enabled) }
    fun setSleepShake(enabled: Boolean) = updateSleep { it.copy(shakeToExtend = enabled) }

    private fun updateSleep(change: (SleepSettings) -> SleepSettings) = launchEdit {
        settings.setSleepSettings(change(settings.sleepSettings.first()))
    }

    private fun launchEdit(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    companion object {
        val SPEEDS = listOf(0.75f, 0.9f, 1.0f, 1.1f, 1.2f, 1.25f, 1.3f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
        val SKIP_SECONDS = listOf(5, 10, 15, 30, 45, 60)
    }
}

/** The auto-rewind choices offered in Settings. */
enum class RewindOption(val mode: AutoRewindMode, val fixedMs: Long) {
    SMART(AutoRewindMode.SMART, 10_000),
    FIXED_5(AutoRewindMode.FIXED, 5_000),
    FIXED_10(AutoRewindMode.FIXED, 10_000),
    FIXED_15(AutoRewindMode.FIXED, 15_000),
    FIXED_30(AutoRewindMode.FIXED, 30_000),
    OFF(AutoRewindMode.OFF, 10_000),
    ;

    companion object {
        fun of(settings: PlaybackSettings): RewindOption = when (settings.autoRewindMode) {
            AutoRewindMode.SMART -> SMART
            AutoRewindMode.OFF -> OFF
            AutoRewindMode.FIXED -> entries.firstOrNull { it.mode == AutoRewindMode.FIXED && it.fixedMs == settings.fixedRewindMs } ?: FIXED_10
        }
    }
}

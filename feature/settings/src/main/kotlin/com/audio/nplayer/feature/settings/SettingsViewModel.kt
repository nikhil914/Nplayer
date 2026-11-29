package com.audio.nplayer.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.model.AutoRewindMode
import com.audio.nplayer.core.model.AutomationSettings
import com.audio.nplayer.core.model.BackupSchedule
import com.audio.nplayer.core.model.DisplaySettings
import com.audio.nplayer.core.model.PlaybackSettings
import com.audio.nplayer.core.model.SleepSettings
import com.audio.nplayer.core.model.ThemeMode
import com.audio.nplayer.core.scanner.LibraryScanner
import dagger.hilt.android.lifecycle.HiltViewModel
import com.audio.nplayer.feature.settings.backup.BackupFormatException
import com.audio.nplayer.feature.settings.backup.BackupRepository
import com.audio.nplayer.feature.settings.backup.ImportResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val rescanOnStart: Boolean = true,
    val display: DisplaySettings = DisplaySettings(),
    val playback: PlaybackSettings = PlaybackSettings(),
    val sleep: SleepSettings = SleepSettings(),
    val automation: AutomationSettings = AutomationSettings(),
)

/** Outcome of an export/import, shown once as a snackbar. */
sealed interface BackupEvent {
    data object Exported : BackupEvent
    data class Imported(val result: ImportResult) : BackupEvent
    data object NotABackup : BackupEvent
    data object Failed : BackupEvent
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val scanner: LibraryScanner,
    private val backups: BackupRepository,
) : ViewModel() {

    private val _backupEvent = MutableStateFlow<BackupEvent?>(null)
    val backupEvent: StateFlow<BackupEvent?> = _backupEvent.asStateFlow()

    fun export(uri: String) = runBackup { backups.export(uri); BackupEvent.Exported }

    fun import(uri: String) = runBackup { BackupEvent.Imported(backups.import(uri)) }

    fun consumeBackupEvent() {
        _backupEvent.value = null
    }

    private fun runBackup(block: suspend () -> BackupEvent) {
        viewModelScope.launch {
            _backupEvent.value = try {
                block()
            } catch (e: BackupFormatException) {
                BackupEvent.NotABackup
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                BackupEvent.Failed
            }
        }
    }

    val uiState: StateFlow<SettingsUiState> =
        combine(settings.rescanOnStart, settings.displaySettings, settings.playbackSettings, settings.sleepSettings, settings.automationSettings, ::SettingsUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun rescan() = scanner.requestScan(full = false)

    fun setRescanOnStart(enabled: Boolean) = launchEdit { settings.setRescanOnStart(enabled) }

    fun setThemeMode(mode: ThemeMode) = launchEdit { settings.setThemeMode(mode) }
    fun setTrueBlack(enabled: Boolean) = launchEdit { settings.setTrueBlack(enabled) }
    fun setBlackStage(enabled: Boolean) = launchEdit { settings.setBlackStage(enabled) }
    fun setOpenOnLibrary(enabled: Boolean) = launchEdit { settings.setOpenOnLibrary(enabled) }
    fun setDynamicColor(enabled: Boolean) = launchEdit { settings.setDynamicColor(enabled) }

    fun setDefaultSpeed(speed: Float) = launchEdit { settings.setDefaultSpeed(speed) }

    fun setSkipBack(ms: Long) = launchEdit {
        settings.setSkipIntervals(ms, settings.playbackSettings.first().skipForwardMs)
    }

    fun setSkipForward(ms: Long) = launchEdit {
        settings.setSkipIntervals(settings.playbackSettings.first().skipBackMs, ms)
    }

    fun setSkipSilence(enabled: Boolean) = launchEdit { settings.setSkipSilence(enabled) }
    fun setVoiceBoost(db: Int) = launchEdit { settings.setVoiceBoost(db) }
    fun setMonoAudio(enabled: Boolean) = launchEdit { settings.setMonoAudio(enabled) }
    fun setEqualizer(preset: com.audio.nplayer.core.model.EqualizerPreset) = launchEdit { settings.setEqualizer(preset) }

    fun setAllowExternalStart(allowed: Boolean) = launchEdit { settings.setAllowExternalStart(allowed) }

    fun setAutoRewind(option: RewindOption) = launchEdit { settings.setAutoRewind(option.mode, option.fixedMs) }

    fun setSleepDefault(minutes: Int) = updateSleep { it.copy(defaultMinutes = minutes) }
    fun setSleepFade(enabled: Boolean) = updateSleep { it.copy(fadeOut = enabled) }
    fun setSleepShake(enabled: Boolean) = updateSleep { it.copy(shakeToExtend = enabled) }

    fun setAutoSleep(enabled: Boolean) = updateAutomation { it.copy(autoSleep = enabled) }
    fun setAutoSleepFrom(minute: Int) = updateAutomation { it.copy(autoSleepFromMinute = minute) }
    fun setAutoSleepUntil(minute: Int) = updateAutomation { it.copy(autoSleepUntilMinute = minute) }
    fun setSkipIntro(seconds: Int) = updateAutomation { it.copy(skipIntroSeconds = seconds) }
    fun setSkipOutro(seconds: Int) = updateAutomation { it.copy(skipOutroSeconds = seconds) }
    fun setNotificationBookmark(enabled: Boolean) = updateAutomation { it.copy(notificationBookmark = enabled) }
    fun setWatchFolders(enabled: Boolean) = updateAutomation { it.copy(watchFolders = enabled) }

    /** Off, or Daily/Weekly into [folderUri] (the UI asks for a folder first when there is none). */
    fun setBackupSchedule(schedule: BackupSchedule, folderUri: String? = null) = updateAutomation {
        it.copy(backupSchedule = schedule, backupFolderUri = folderUri ?: it.backupFolderUri)
    }

    private fun updateAutomation(change: (AutomationSettings) -> AutomationSettings) = launchEdit { settings.updateAutomation(change) }

    private fun updateSleep(change: (SleepSettings) -> SleepSettings) = launchEdit {
        settings.setSleepSettings(change(settings.sleepSettings.first()))
    }

    private fun launchEdit(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    companion object {
        val SPEEDS = listOf(0.75f, 0.9f, 1.0f, 1.1f, 1.2f, 1.25f, 1.3f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
        val SKIP_SECONDS = listOf(5, 10, 15, 30, 45, 60)
        /** Night window choices, minutes after midnight. */
        val AUTO_SLEEP_FROM = listOf(19, 20, 21, 22, 23, 0).map { it * 60 }
        val AUTO_SLEEP_UNTIL = listOf(4, 5, 6, 7, 8, 9).map { it * 60 }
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

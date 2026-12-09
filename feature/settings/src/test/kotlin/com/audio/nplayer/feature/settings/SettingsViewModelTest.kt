package com.audio.nplayer.feature.settings

import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.model.AutoRewindMode
import com.audio.nplayer.core.model.DisplaySettings
import com.audio.nplayer.core.model.LibraryPrefs
import com.audio.nplayer.core.model.LibraryTab
import com.audio.nplayer.core.model.PlaybackSettings
import com.audio.nplayer.core.model.SleepSettings
import com.audio.nplayer.core.model.ThemeMode
import com.audio.nplayer.core.scanner.LibraryScanner
import com.audio.nplayer.core.scanner.ScanState
import com.audio.nplayer.feature.settings.backup.BackupFormatException
import com.audio.nplayer.feature.settings.backup.BackupRepository
import com.audio.nplayer.feature.settings.backup.ImportResult
import com.audio.nplayer.feature.settings.tabs.TabsEditor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val repo = FakeSettingsRepository()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private val backups = FakeBackups()

    private fun vm() = SettingsViewModel(repo, FakeScanner(), backups)

    @Test
    fun `display toggles take effect immediately`() = runTest(dispatcher) {
        val vm = vm()
        backgroundScope.launch { vm.uiState.collect {} }
        vm.setThemeMode(ThemeMode.DARK)
        vm.setTrueBlack(true)
        assertEquals(ThemeMode.DARK, vm.uiState.value.display.themeMode)
        assertTrue(vm.uiState.value.display.trueBlack)
    }

    @Test
    fun `skip intervals are set independently`() = runTest(dispatcher) {
        val vm = vm()
        backgroundScope.launch { vm.uiState.collect {} }
        vm.setSkipBack(10_000)
        vm.setSkipForward(45_000)
        assertEquals(10_000L, vm.uiState.value.playback.skipBackMs)
        assertEquals(45_000L, vm.uiState.value.playback.skipForwardMs)
    }

    @Test
    fun `auto-rewind options map to mode and amount`() = runTest(dispatcher) {
        val vm = vm()
        backgroundScope.launch { vm.uiState.collect {} }
        vm.setAutoRewind(RewindOption.FIXED_15)
        assertEquals(AutoRewindMode.FIXED, vm.uiState.value.playback.autoRewindMode)
        assertEquals(RewindOption.FIXED_15, RewindOption.of(vm.uiState.value.playback))
        vm.setAutoRewind(RewindOption.OFF)
        assertEquals(RewindOption.OFF, RewindOption.of(vm.uiState.value.playback))
    }

    @Test
    fun `sleep settings keep the other fields`() = runTest(dispatcher) {
        val vm = vm()
        backgroundScope.launch { vm.uiState.collect {} }
        vm.setSleepDefault(45)
        vm.setSleepFade(false)
        assertEquals(SleepSettings(defaultMinutes = 45, fadeOut = false, shakeToExtend = true), vm.uiState.value.sleep)
    }

    @Test
    fun `export and import report their outcome once`() = runTest(dispatcher) {
        val vm = vm()
        vm.export("content://doc/1")
        assertEquals(listOf("content://doc/1"), backups.exported)
        assertEquals(BackupEvent.Exported, vm.backupEvent.value)
        vm.consumeBackupEvent()
        assertEquals(null, vm.backupEvent.value)

        vm.import("content://doc/2")
        assertEquals(BackupEvent.Imported(ImportResult(2, 1, 3, 1)), vm.backupEvent.value)

        backups.importResult = { throw BackupFormatException("nope") }
        vm.import("content://doc/3")
        assertEquals(BackupEvent.NotABackup, vm.backupEvent.value)

        backups.importResult = { throw java.io.IOException("gone") }
        vm.import("content://doc/4")
        assertEquals(BackupEvent.Failed, vm.backupEvent.value)
    }

    @Test
    fun `tabs editor keeps Books first and visible`() {
        val tabs = LibraryTab.Legacy
        assertEquals(tabs, TabsEditor.setVisible(tabs, LibraryTab.BOOKS, false))
        assertEquals(tabs, TabsEditor.move(tabs, LibraryTab.AUTHORS, -1))
        val hidden = TabsEditor.setVisible(tabs, LibraryTab.GENRES, false)
        assertFalse(LibraryTab.GENRES in hidden)
        assertEquals(LibraryTab.GENRES, TabsEditor.setVisible(hidden, LibraryTab.GENRES, true).last())
        val moved = TabsEditor.move(tabs, LibraryTab.SERIES, -2)
        assertEquals(listOf(LibraryTab.BOOKS, LibraryTab.SERIES, LibraryTab.AUTHORS, LibraryTab.NARRATORS), moved.take(4))
        assertEquals(hidden, TabsEditor.move(hidden, LibraryTab.GENRES, 1)) // hidden tab: no-op
    }
}

private class FakeBackups : BackupRepository {
    var importResult: () -> ImportResult = { ImportResult(2, 1, 3, 1) }
    val exported = mutableListOf<String>()
    override suspend fun export(destinationUri: String) { exported += destinationUri }
    override suspend fun import(sourceUri: String): ImportResult = importResult()
}

private class FakeScanner : LibraryScanner {
    override val state: Flow<ScanState> = MutableStateFlow(ScanState.Idle)
    override fun requestScan(full: Boolean, userStarted: Boolean) = Unit
}

private class FakeSettingsRepository : SettingsRepository {
    val automation = MutableStateFlow(com.audio.nplayer.core.model.AutomationSettings())
    override val automationSettings: Flow<com.audio.nplayer.core.model.AutomationSettings> = automation
    override suspend fun updateAutomation(change: (com.audio.nplayer.core.model.AutomationSettings) -> com.audio.nplayer.core.model.AutomationSettings) { automation.value = change(automation.value) }
    private val display = MutableStateFlow(DisplaySettings())
    private val playback = MutableStateFlow(PlaybackSettings())
    private val sleep = MutableStateFlow(SleepSettings())
    private val tabs = MutableStateFlow(LibraryTab.Default)
    override val displaySettings: Flow<DisplaySettings> = display
    override val onboardingCompleted: Flow<Boolean> = MutableStateFlow(true)
    override val playbackSettings: Flow<PlaybackSettings> = playback
    override val libraryPrefs: Flow<LibraryPrefs> = MutableStateFlow(LibraryPrefs())
    override val recentSearches: Flow<List<String>> = MutableStateFlow(emptyList())
    override val sleepSettings: Flow<SleepSettings> = sleep
    override val libraryTabs: Flow<List<LibraryTab>> = tabs
    override suspend fun setThemeMode(mode: ThemeMode) = display.update { it.copy(themeMode = mode) }
    override suspend fun setTrueBlack(enabled: Boolean) = display.update { it.copy(trueBlack = enabled) }
    override suspend fun setDynamicColor(enabled: Boolean) = display.update { it.copy(dynamicColor = enabled) }
    override suspend fun setOnboardingCompleted(completed: Boolean) = Unit
    override suspend fun setDefaultSpeed(speed: Float) = playback.update { it.copy(defaultSpeed = speed) }
    override suspend fun setSkipIntervals(backMs: Long, forwardMs: Long) = playback.update { it.copy(skipBackMs = backMs, skipForwardMs = forwardMs) }
    override suspend fun setAutoRewind(mode: AutoRewindMode, fixedMs: Long) = playback.update { it.copy(autoRewindMode = mode, fixedRewindMs = fixedMs) }
    override suspend fun setSleepSettings(settings: SleepSettings) { sleep.value = settings }
    override suspend fun setAllowExternalStart(allowed: Boolean) = playback.update { it.copy(allowExternalStart = allowed) }
    override suspend fun setSkipSilence(enabled: Boolean) = playback.update { it.copy(skipSilence = enabled) }
    override suspend fun setVoiceBoost(db: Int) = playback.update { it.copy(voiceBoostDb = db) }
    override suspend fun setMonoAudio(enabled: Boolean) = playback.update { it.copy(monoAudio = enabled) }
    override suspend fun setEqualizer(preset: com.audio.nplayer.core.model.EqualizerPreset) = playback.update { it.copy(equalizer = preset) }
    override suspend fun setLibraryTabs(tabs: List<LibraryTab>) { this.tabs.value = tabs }
    val rescan = MutableStateFlow(true)
    override val rescanOnStart: Flow<Boolean> = rescan
    override suspend fun setRescanOnStart(enabled: Boolean) { rescan.value = enabled }
    override suspend fun setLibraryPrefs(prefs: LibraryPrefs) = Unit
    override suspend fun addRecentSearch(query: String) = Unit
    override suspend fun clearRecentSearches() = Unit
}

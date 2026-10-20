package com.audio.nplayer.feature.settings

import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.model.DisplaySettings
import com.audio.nplayer.core.model.ThemeMode
import com.audio.nplayer.core.scanner.LibraryScanner
import com.audio.nplayer.core.scanner.ScanState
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `display toggles take effect immediately`() = runTest(dispatcher) {
        val repo = FakeSettingsRepository()
        val vm = SettingsViewModel(repo, FakeScanner())
        backgroundScope.launch { vm.display.collect {} }

        vm.setThemeMode(ThemeMode.DARK)
        vm.setTrueBlack(true)

        assertEquals(ThemeMode.DARK, vm.display.value.themeMode)
        assertTrue(vm.display.value.trueBlack)
    }
}

private class FakeScanner : LibraryScanner {
    override val state: Flow<ScanState> = MutableStateFlow(ScanState.Idle)
    override fun requestScan(full: Boolean) = Unit
}

private class FakeSettingsRepository : SettingsRepository {
    private val display = MutableStateFlow(DisplaySettings())
    private val onboarding = MutableStateFlow(false)
    override val displaySettings: Flow<DisplaySettings> = display
    override val onboardingCompleted: Flow<Boolean> = onboarding
    override suspend fun setThemeMode(mode: ThemeMode) = display.update { it.copy(themeMode = mode) }
    override suspend fun setTrueBlack(enabled: Boolean) = display.update { it.copy(trueBlack = enabled) }
    override suspend fun setDynamicColor(enabled: Boolean) = display.update { it.copy(dynamicColor = enabled) }
    override suspend fun setOnboardingCompleted(completed: Boolean) { onboarding.value = completed }
    override val playbackSettings: Flow<com.audio.nplayer.core.model.PlaybackSettings> = MutableStateFlow(com.audio.nplayer.core.model.PlaybackSettings())
    override suspend fun setDefaultSpeed(speed: Float) = Unit
    override val libraryPrefs: Flow<com.audio.nplayer.core.model.LibraryPrefs> = MutableStateFlow(com.audio.nplayer.core.model.LibraryPrefs())
    override val recentSearches: Flow<List<String>> = MutableStateFlow(emptyList())
    override suspend fun setLibraryPrefs(prefs: com.audio.nplayer.core.model.LibraryPrefs) = Unit
    override suspend fun addRecentSearch(query: String) = Unit
    override suspend fun clearRecentSearches() = Unit
}

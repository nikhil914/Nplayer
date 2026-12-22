package com.audio.nplayer.core.datastore

import com.audio.nplayer.core.model.AutoRewindMode
import com.audio.nplayer.core.model.AutomationSettings
import com.audio.nplayer.core.model.DisplaySettings
import com.audio.nplayer.core.model.LibraryTab
import com.audio.nplayer.core.model.SleepSettings
import com.audio.nplayer.core.model.LibraryPrefs
import com.audio.nplayer.core.model.PlaybackSettings
import com.audio.nplayer.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow

/** Settings access for the rest of the app (§7). */
interface SettingsRepository {
    val displaySettings: Flow<DisplaySettings>
    val onboardingCompleted: Flow<Boolean>
    val playbackSettings: Flow<PlaybackSettings>
    val libraryPrefs: Flow<LibraryPrefs>
    /** Most recent first, max 10. */
    val recentSearches: Flow<List<String>>
    val sleepSettings: Flow<SleepSettings>
    /** Visible Library tabs in the user's order (Books is always first and visible). */
    val libraryTabs: Flow<List<LibraryTab>>
    /** Incremental rescan when the app starts (default on). */
    val rescanOnStart: Flow<Boolean>
    val automationSettings: Flow<AutomationSettings>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setTrueBlack(enabled: Boolean)
    suspend fun setDynamicColor(enabled: Boolean)
    /** "Now Playing background: Black". Default no-op so test fakes need not implement it. */
    suspend fun setBlackStage(enabled: Boolean) {}
    /** "Open app on: Library". Default no-op so test fakes need not implement it. */
    suspend fun setOpenOnLibrary(enabled: Boolean) {}

    /** Home sections switched off in Edit Home, by section name. */
    val homeHiddenSections: Flow<Set<String>> get() = kotlinx.coroutines.flow.flowOf(emptySet())
    suspend fun setHomeSectionVisible(section: String, visible: Boolean) {}

    /** Library › People shows narrators instead of authors. */
    val peopleShowsNarrators: Flow<Boolean> get() = kotlinx.coroutines.flow.flowOf(false)
    suspend fun setPeopleShowsNarrators(narrators: Boolean) {}

    /** Listening goal per calendar week in minutes; 0 = no goal. */
    val weeklyGoalMinutes: Flow<Int> get() = kotlinx.coroutines.flow.flowOf(0)
    suspend fun setWeeklyGoalMinutes(minutes: Int) {}

    /** Now Playing speed memory: last speed other than 1× and the preferred scope of a change. */
    val speedMemory: Flow<SpeedMemory> get() = kotlinx.coroutines.flow.flowOf(SpeedMemory())
    suspend fun updateSpeedMemory(change: (SpeedMemory) -> SpeedMemory) {}
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setDefaultSpeed(speed: Float)
    suspend fun setSkipIntervals(backMs: Long, forwardMs: Long)
    suspend fun setAutoRewind(mode: AutoRewindMode, fixedMs: Long)
    suspend fun setSleepSettings(settings: SleepSettings)
    suspend fun setAllowExternalStart(allowed: Boolean)
    suspend fun setSkipSilence(enabled: Boolean)
    suspend fun setVoiceBoost(db: Int)
    suspend fun setMonoAudio(enabled: Boolean)
    suspend fun setEqualizer(preset: com.audio.nplayer.core.model.EqualizerPreset)
    suspend fun setLibraryTabs(tabs: List<LibraryTab>)
    suspend fun setRescanOnStart(enabled: Boolean)
    suspend fun setLibraryPrefs(prefs: LibraryPrefs)
    suspend fun addRecentSearch(query: String)
    suspend fun clearRecentSearches()
    suspend fun updateAutomation(change: (AutomationSettings) -> AutomationSettings)
}

/** Remembered by the Now Playing speed controls. */
data class SpeedMemory(
    /** Long-press on Speed toggles between 1× and this. */
    val lastCustomSpeed: Float = 1.5f,
    /** The popover's "All books" choice is remembered as the user's preferred scope. */
    val allBooks: Boolean = false,
)

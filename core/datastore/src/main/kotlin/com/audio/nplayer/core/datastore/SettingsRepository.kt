package com.audio.nplayer.core.datastore

import com.audio.nplayer.core.model.DisplaySettings
import com.audio.nplayer.core.model.LibraryPrefs
import com.audio.nplayer.core.model.PlaybackSettings
import com.audio.nplayer.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow

/** Settings access for the rest of the app. The full §7 surface is added in M7. */
interface SettingsRepository {
    val displaySettings: Flow<DisplaySettings>
    val onboardingCompleted: Flow<Boolean>
    val playbackSettings: Flow<PlaybackSettings>
    val libraryPrefs: Flow<LibraryPrefs>
    /** Most recent first, max 10. */
    val recentSearches: Flow<List<String>>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setTrueBlack(enabled: Boolean)
    suspend fun setDynamicColor(enabled: Boolean)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setDefaultSpeed(speed: Float)
    suspend fun setLibraryPrefs(prefs: LibraryPrefs)
    suspend fun addRecentSearch(query: String)
    suspend fun clearRecentSearches()
}

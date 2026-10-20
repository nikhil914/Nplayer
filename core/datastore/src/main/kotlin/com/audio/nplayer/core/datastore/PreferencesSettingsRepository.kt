package com.audio.nplayer.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.audio.nplayer.core.model.DisplaySettings
import com.audio.nplayer.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class PreferencesSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val displaySettings: Flow<DisplaySettings> = dataStore.data
        .map { prefs ->
            DisplaySettings(
                themeMode = prefs[Keys.THEME_MODE].toThemeMode(),
                trueBlack = prefs[Keys.TRUE_BLACK] ?: false,
                dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            )
        }
        .distinctUntilChanged()

    override val onboardingCompleted: Flow<Boolean> = dataStore.data
        .map { it[Keys.ONBOARDING_COMPLETED] ?: false }
        .distinctUntilChanged()

    override suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME_MODE] = mode.name }

    override suspend fun setTrueBlack(enabled: Boolean) = edit { it[Keys.TRUE_BLACK] = enabled }

    override suspend fun setDynamicColor(enabled: Boolean) = edit { it[Keys.DYNAMIC_COLOR] = enabled }

    override suspend fun setOnboardingCompleted(completed: Boolean) =
        edit { it[Keys.ONBOARDING_COMPLETED] = completed }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        dataStore.edit(block)
    }

    private fun String?.toThemeMode(): ThemeMode =
        ThemeMode.entries.firstOrNull { it.name == this } ?: ThemeMode.SYSTEM

    private object Keys {
        val THEME_MODE = stringPreferencesKey("display_theme_mode")
        val TRUE_BLACK = booleanPreferencesKey("display_true_black")
        val DYNAMIC_COLOR = booleanPreferencesKey("display_dynamic_color")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}

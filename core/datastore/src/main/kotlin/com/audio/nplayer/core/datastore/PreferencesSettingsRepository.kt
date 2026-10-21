package com.audio.nplayer.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.audio.nplayer.core.model.AutoRewindMode
import com.audio.nplayer.core.model.DisplaySettings
import com.audio.nplayer.core.model.LibraryFilter
import com.audio.nplayer.core.model.LibraryPrefs
import com.audio.nplayer.core.model.LibraryTab
import com.audio.nplayer.core.model.SleepSettings
import com.audio.nplayer.core.model.LibrarySort
import com.audio.nplayer.core.model.LibraryViewMode
import com.audio.nplayer.core.model.PlaybackSettings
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

    override val playbackSettings: Flow<PlaybackSettings> = dataStore.data
        .map { prefs ->
            PlaybackSettings(
                defaultSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
                autoRewindMode = AutoRewindMode.entries.firstOrNull { it.name == prefs[Keys.AUTO_REWIND] } ?: AutoRewindMode.SMART,
                fixedRewindMs = prefs[Keys.FIXED_REWIND_MS] ?: PlaybackSettings().fixedRewindMs,
                skipBackMs = prefs[Keys.SKIP_BACK_MS] ?: PlaybackSettings().skipBackMs,
                skipForwardMs = prefs[Keys.SKIP_FORWARD_MS] ?: PlaybackSettings().skipForwardMs,
                allowExternalStart = prefs[Keys.ALLOW_EXTERNAL_START] ?: PlaybackSettings().allowExternalStart,
                skipSilence = prefs[Keys.SKIP_SILENCE] ?: false,
                voiceBoostDb = prefs[Keys.VOICE_BOOST_DB] ?: 0,
                monoAudio = prefs[Keys.MONO_AUDIO] ?: false,
            )
        }
        .distinctUntilChanged()

    override suspend fun setDefaultSpeed(speed: Float) = edit { it[Keys.DEFAULT_SPEED] = speed }

    override suspend fun setSkipIntervals(backMs: Long, forwardMs: Long) = edit {
        it[Keys.SKIP_BACK_MS] = backMs
        it[Keys.SKIP_FORWARD_MS] = forwardMs
    }

    override suspend fun setAutoRewind(mode: AutoRewindMode, fixedMs: Long) = edit {
        it[Keys.AUTO_REWIND] = mode.name
        it[Keys.FIXED_REWIND_MS] = fixedMs
    }

    override suspend fun setAllowExternalStart(allowed: Boolean) = edit { it[Keys.ALLOW_EXTERNAL_START] = allowed }

    override suspend fun setSkipSilence(enabled: Boolean) = edit { it[Keys.SKIP_SILENCE] = enabled }

    override suspend fun setVoiceBoost(db: Int) = edit { it[Keys.VOICE_BOOST_DB] = db.coerceIn(0, 12) }

    override suspend fun setMonoAudio(enabled: Boolean) = edit { it[Keys.MONO_AUDIO] = enabled }

    override val sleepSettings: Flow<SleepSettings> = dataStore.data
        .map { prefs ->
            val defaults = SleepSettings()
            SleepSettings(
                defaultMinutes = prefs[Keys.SLEEP_DEFAULT_MIN] ?: defaults.defaultMinutes,
                fadeOut = prefs[Keys.SLEEP_FADE] ?: defaults.fadeOut,
                shakeToExtend = prefs[Keys.SLEEP_SHAKE] ?: defaults.shakeToExtend,
            )
        }
        .distinctUntilChanged()

    override suspend fun setSleepSettings(settings: SleepSettings) = edit {
        it[Keys.SLEEP_DEFAULT_MIN] = settings.defaultMinutes
        it[Keys.SLEEP_FADE] = settings.fadeOut
        it[Keys.SLEEP_SHAKE] = settings.shakeToExtend
    }

    override val libraryTabs: Flow<List<LibraryTab>> = dataStore.data
        .map { prefs -> LibraryTabsCodec.decode(prefs[Keys.LIBRARY_TABS]) }
        .distinctUntilChanged()

    override val rescanOnStart: Flow<Boolean> = dataStore.data.map { it[Keys.RESCAN_ON_START] ?: true }.distinctUntilChanged()

    override suspend fun setRescanOnStart(enabled: Boolean) = edit { it[Keys.RESCAN_ON_START] = enabled }

    override suspend fun setLibraryTabs(tabs: List<LibraryTab>) = edit { it[Keys.LIBRARY_TABS] = LibraryTabsCodec.encode(tabs) }

    override val libraryPrefs: Flow<LibraryPrefs> = dataStore.data
        .map { prefs ->
            LibraryPrefs(
                filter = enumOr(prefs[Keys.LIBRARY_FILTER], LibraryFilter.ALL),
                sort = enumOr(prefs[Keys.LIBRARY_SORT], LibrarySort.RECENTLY_PLAYED),
                viewMode = enumOr(prefs[Keys.LIBRARY_VIEW], LibraryViewMode.LIST),
            )
        }
        .distinctUntilChanged()

    override suspend fun setLibraryPrefs(prefs: LibraryPrefs) = edit {
        it[Keys.LIBRARY_FILTER] = prefs.filter.name
        it[Keys.LIBRARY_SORT] = prefs.sort.name
        it[Keys.LIBRARY_VIEW] = prefs.viewMode.name
    }

    override val recentSearches: Flow<List<String>> = dataStore.data
        .map { prefs -> prefs[Keys.RECENT_SEARCHES]?.split(SEPARATOR)?.filter { it.isNotBlank() }.orEmpty() }
        .distinctUntilChanged()

    override suspend fun addRecentSearch(query: String) = edit { prefs ->
        val q = query.trim().replace(SEPARATOR, " ")
        if (q.isEmpty()) return@edit
        val current = prefs[Keys.RECENT_SEARCHES]?.split(SEPARATOR)?.filter { it.isNotBlank() }.orEmpty()
        prefs[Keys.RECENT_SEARCHES] = (listOf(q) + current.filterNot { it.equals(q, ignoreCase = true) }).take(MAX_RECENT).joinToString(SEPARATOR)
    }

    override suspend fun clearRecentSearches() = edit { it.remove(Keys.RECENT_SEARCHES) }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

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

    private companion object {
        const val SEPARATOR = "\u001F"
        const val MAX_RECENT = 10
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("display_theme_mode")
        val TRUE_BLACK = booleanPreferencesKey("display_true_black")
        val DYNAMIC_COLOR = booleanPreferencesKey("display_dynamic_color")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DEFAULT_SPEED = floatPreferencesKey("playback_default_speed")
        val AUTO_REWIND = stringPreferencesKey("playback_auto_rewind")
        val LIBRARY_FILTER = stringPreferencesKey("library_filter")
        val LIBRARY_SORT = stringPreferencesKey("library_sort")
        val LIBRARY_VIEW = stringPreferencesKey("library_view")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val FIXED_REWIND_MS = longPreferencesKey("playback_fixed_rewind_ms")
        val SKIP_BACK_MS = longPreferencesKey("playback_skip_back_ms")
        val SKIP_FORWARD_MS = longPreferencesKey("playback_skip_forward_ms")
        val SLEEP_DEFAULT_MIN = intPreferencesKey("sleep_default_minutes")
        val SLEEP_FADE = booleanPreferencesKey("sleep_fade_out")
        val SLEEP_SHAKE = booleanPreferencesKey("sleep_shake_to_extend")
        val LIBRARY_TABS = stringPreferencesKey("library_tabs")
        val RESCAN_ON_START = booleanPreferencesKey("library_rescan_on_start")
        val ALLOW_EXTERNAL_START = booleanPreferencesKey("playback_allow_external_start")
        val SKIP_SILENCE = booleanPreferencesKey("sound_skip_silence")
        val VOICE_BOOST_DB = intPreferencesKey("sound_voice_boost_db")
        val MONO_AUDIO = booleanPreferencesKey("sound_mono")
    }
}

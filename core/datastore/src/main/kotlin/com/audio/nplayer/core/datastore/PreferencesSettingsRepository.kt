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
import com.audio.nplayer.core.model.AutomationSettings
import com.audio.nplayer.core.model.BackupSchedule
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
                blackStage = prefs[Keys.BLACK_STAGE] ?: false,
                openOnLibrary = prefs[Keys.OPEN_ON_LIBRARY] ?: false,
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
                equalizer = enumOr(prefs[Keys.EQUALIZER], com.audio.nplayer.core.model.EqualizerPreset.OFF),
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

    override suspend fun setEqualizer(preset: com.audio.nplayer.core.model.EqualizerPreset) = edit { it[Keys.EQUALIZER] = preset.name }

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

    override val automationSettings: Flow<AutomationSettings> = dataStore.data
        .map { it.toAutomation() }
        .distinctUntilChanged()

    override suspend fun updateAutomation(change: (AutomationSettings) -> AutomationSettings) = edit { prefs ->
        val a = change(prefs.toAutomation())
        prefs[Keys.AUTO_SLEEP] = a.autoSleep
        prefs[Keys.AUTO_SLEEP_FROM] = a.autoSleepFromMinute.coerceIn(0, MINUTES_PER_DAY - 1)
        prefs[Keys.AUTO_SLEEP_UNTIL] = a.autoSleepUntilMinute.coerceIn(0, MINUTES_PER_DAY - 1)
        prefs[Keys.SKIP_INTRO_S] = a.skipIntroSeconds.coerceIn(0, MAX_INTRO_OUTRO_S)
        prefs[Keys.SKIP_OUTRO_S] = a.skipOutroSeconds.coerceIn(0, MAX_INTRO_OUTRO_S)
        prefs[Keys.NOTIFICATION_BOOKMARK] = a.notificationBookmark
        prefs[Keys.WATCH_FOLDERS] = a.watchFolders
        prefs[Keys.BACKUP_SCHEDULE] = a.backupSchedule.name
        a.backupFolderUri?.let { prefs[Keys.BACKUP_FOLDER] = it } ?: prefs.remove(Keys.BACKUP_FOLDER)
        prefs[Keys.LAST_BACKUP_AT] = a.lastBackupAt
    }

    private fun Preferences.toAutomation(): AutomationSettings {
        val d = AutomationSettings()
        return AutomationSettings(
            autoSleep = this[Keys.AUTO_SLEEP] ?: d.autoSleep,
            autoSleepFromMinute = this[Keys.AUTO_SLEEP_FROM] ?: d.autoSleepFromMinute,
            autoSleepUntilMinute = this[Keys.AUTO_SLEEP_UNTIL] ?: d.autoSleepUntilMinute,
            skipIntroSeconds = this[Keys.SKIP_INTRO_S] ?: d.skipIntroSeconds,
            skipOutroSeconds = this[Keys.SKIP_OUTRO_S] ?: d.skipOutroSeconds,
            notificationBookmark = this[Keys.NOTIFICATION_BOOKMARK] ?: d.notificationBookmark,
            watchFolders = this[Keys.WATCH_FOLDERS] ?: d.watchFolders,
            backupSchedule = enumOr(this[Keys.BACKUP_SCHEDULE], d.backupSchedule),
            backupFolderUri = this[Keys.BACKUP_FOLDER],
            lastBackupAt = this[Keys.LAST_BACKUP_AT] ?: d.lastBackupAt,
        )
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

    override suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME_MODE] = mode.name }

    override suspend fun setTrueBlack(enabled: Boolean) = edit { it[Keys.TRUE_BLACK] = enabled }

    override suspend fun setDynamicColor(enabled: Boolean) = edit { it[Keys.DYNAMIC_COLOR] = enabled }

    override suspend fun setBlackStage(enabled: Boolean) = edit { it[Keys.BLACK_STAGE] = enabled }

    override suspend fun setOpenOnLibrary(enabled: Boolean) = edit { it[Keys.OPEN_ON_LIBRARY] = enabled }

    override val homeHiddenSections: Flow<Set<String>> = dataStore.data
        .map { it[Keys.HOME_HIDDEN_SECTIONS] ?: emptySet() }
        .distinctUntilChanged()

    override suspend fun setHomeSectionVisible(section: String, visible: Boolean) = edit { prefs ->
        val hidden = prefs[Keys.HOME_HIDDEN_SECTIONS] ?: emptySet()
        prefs[Keys.HOME_HIDDEN_SECTIONS] = if (visible) hidden - section else hidden + section
    }

    override val peopleShowsNarrators: Flow<Boolean> = dataStore.data
        .map { it[Keys.PEOPLE_NARRATORS] ?: false }
        .distinctUntilChanged()

    override suspend fun setPeopleShowsNarrators(narrators: Boolean) = edit { it[Keys.PEOPLE_NARRATORS] = narrators }

    override val weeklyGoalMinutes: Flow<Int> = dataStore.data
        .map { it[Keys.WEEKLY_GOAL_MIN] ?: 0 }
        .distinctUntilChanged()

    override suspend fun setWeeklyGoalMinutes(minutes: Int) = edit { it[Keys.WEEKLY_GOAL_MIN] = minutes.coerceAtLeast(0) }

    override val speedMemory: Flow<SpeedMemory> = dataStore.data
        .map { SpeedMemory(lastCustomSpeed = it[Keys.LAST_CUSTOM_SPEED] ?: SpeedMemory().lastCustomSpeed, allBooks = it[Keys.SPEED_ALL_BOOKS] ?: false) }
        .distinctUntilChanged()

    override suspend fun updateSpeedMemory(change: (SpeedMemory) -> SpeedMemory) = edit { prefs ->
        val m = change(SpeedMemory(prefs[Keys.LAST_CUSTOM_SPEED] ?: SpeedMemory().lastCustomSpeed, prefs[Keys.SPEED_ALL_BOOKS] ?: false))
        prefs[Keys.LAST_CUSTOM_SPEED] = m.lastCustomSpeed
        prefs[Keys.SPEED_ALL_BOOKS] = m.allBooks
    }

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
        const val MINUTES_PER_DAY = 24 * 60
        const val MAX_INTRO_OUTRO_S = 120
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("display_theme_mode")
        val TRUE_BLACK = booleanPreferencesKey("display_true_black")
        val DYNAMIC_COLOR = booleanPreferencesKey("display_dynamic_color")
        val BLACK_STAGE = booleanPreferencesKey("display_black_stage")
        val OPEN_ON_LIBRARY = booleanPreferencesKey("display_open_on_library")
        val HOME_HIDDEN_SECTIONS = androidx.datastore.preferences.core.stringSetPreferencesKey("home_hidden_sections")
        val PEOPLE_NARRATORS = booleanPreferencesKey("library_people_narrators")
        val WEEKLY_GOAL_MIN = intPreferencesKey("stats_weekly_goal_minutes")
        val LAST_CUSTOM_SPEED = floatPreferencesKey("player_last_custom_speed")
        val SPEED_ALL_BOOKS = booleanPreferencesKey("player_speed_all_books")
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
        val EQUALIZER = stringPreferencesKey("sound_equalizer")
        val AUTO_SLEEP = booleanPreferencesKey("auto_sleep")
        val AUTO_SLEEP_FROM = intPreferencesKey("auto_sleep_from_minute")
        val AUTO_SLEEP_UNTIL = intPreferencesKey("auto_sleep_until_minute")
        val SKIP_INTRO_S = intPreferencesKey("auto_skip_intro_s")
        val SKIP_OUTRO_S = intPreferencesKey("auto_skip_outro_s")
        val NOTIFICATION_BOOKMARK = booleanPreferencesKey("auto_notification_bookmark")
        val WATCH_FOLDERS = booleanPreferencesKey("auto_watch_folders")
        val BACKUP_SCHEDULE = stringPreferencesKey("auto_backup_schedule")
        val BACKUP_FOLDER = stringPreferencesKey("auto_backup_folder")
        val LAST_BACKUP_AT = longPreferencesKey("auto_backup_last_at")
    }
}

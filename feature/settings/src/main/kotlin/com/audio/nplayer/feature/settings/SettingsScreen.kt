package com.audio.nplayer.feature.settings

import android.os.Build
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.ConfirmDialog
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.component.SwitchRow
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.AutomationSettings
import com.audio.nplayer.core.model.BackupSchedule
import com.audio.nplayer.core.model.EqualizerPreset
import com.audio.nplayer.core.model.SleepSettings
import com.audio.nplayer.core.model.ThemeMode

/** Navigation out of Settings. */
class SettingsNavigation(
    val onBack: () -> Unit = {},
    val onOpenLibraryFolders: () -> Unit = {},
    val onOpenHiddenBooks: () -> Unit = {},
    val onOpenManageTabs: () -> Unit = {},
    val onOpenLicences: () -> Unit = {},
    val onOpenStats: () -> Unit = {},
)

/** Every change Settings can make. */
internal class SettingsCallbacks(
    val onRescan: () -> Unit = {},
    val onRescanOnStart: (Boolean) -> Unit = {},
    val onThemeMode: (ThemeMode) -> Unit = {},
    val onTrueBlack: (Boolean) -> Unit = {},
    val onBlackStage: (Boolean) -> Unit = {},
    val onOpenOnLibrary: (Boolean) -> Unit = {},
    val onDynamicColor: (Boolean) -> Unit = {},
    val onDefaultSpeed: (Float) -> Unit = {},
    val onSkipBack: (Long) -> Unit = {},
    val onSkipForward: (Long) -> Unit = {},
    val onAutoRewind: (RewindOption) -> Unit = {},
    val onAllowExternalStart: (Boolean) -> Unit = {},
    val onSkipSilence: (Boolean) -> Unit = {},
    val onVoiceBoost: (Int) -> Unit = {},
    val onMonoAudio: (Boolean) -> Unit = {},
    val onEqualizer: (EqualizerPreset) -> Unit = {},
    val onSleepDefault: (Int) -> Unit = {},
    val onSleepFade: (Boolean) -> Unit = {},
    val onSleepShake: (Boolean) -> Unit = {},
    val onAutoSleep: (Boolean) -> Unit = {},
    val onAutoSleepFrom: (Int) -> Unit = {},
    val onAutoSleepUntil: (Int) -> Unit = {},
    val onSkipIntro: (Int) -> Unit = {},
    val onSkipOutro: (Int) -> Unit = {},
    val onNotificationBookmark: (Boolean) -> Unit = {},
    val onWatchFolders: (Boolean) -> Unit = {},
    val onBackupSchedule: (BackupSchedule) -> Unit = {},
    val onBackupFolder: () -> Unit = {},
    val onExport: () -> Unit = {},
    val onImport: () -> Unit = {},
)

@Composable
internal fun SettingsRoute(navigation: SettingsNavigation, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val backupEvent by viewModel.backupEvent.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(backupEvent) {
        val event = backupEvent ?: return@LaunchedEffect
        viewModel.consumeBackupEvent()
        snackbar.showSnackbar(event.message(resources))
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME)) { uri ->
        uri?.let { viewModel.export(it.toString()) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.import(it.toString()) }
    }
    var confirmImport by rememberSaveable { mutableStateOf(false) }
    // Scheduled backup: a folder is chosen (and its access kept) before the schedule is saved.
    var pendingSchedule by rememberSaveable { mutableStateOf(BackupSchedule.DAILY) }
    val context = LocalContext.current
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
        viewModel.setBackupSchedule(pendingSchedule, uri.toString())
    }
    SettingsScreen(
        state = state,
        snackbar = snackbar,
        navigation = navigation,
        servers = { com.audio.nplayer.feature.settings.servers.ServersGroup() },
        callbacks = SettingsCallbacks(
            onRescan = viewModel::rescan,
            onRescanOnStart = viewModel::setRescanOnStart,
            onThemeMode = viewModel::setThemeMode,
            onTrueBlack = viewModel::setTrueBlack,
            onBlackStage = viewModel::setBlackStage,
            onOpenOnLibrary = viewModel::setOpenOnLibrary,
            onDynamicColor = viewModel::setDynamicColor,
            onDefaultSpeed = viewModel::setDefaultSpeed,
            onSkipBack = viewModel::setSkipBack,
            onSkipForward = viewModel::setSkipForward,
            onAutoRewind = viewModel::setAutoRewind,
            onAllowExternalStart = viewModel::setAllowExternalStart,
            onSkipSilence = viewModel::setSkipSilence,
            onVoiceBoost = viewModel::setVoiceBoost,
            onMonoAudio = viewModel::setMonoAudio,
            onEqualizer = viewModel::setEqualizer,
            onSleepDefault = viewModel::setSleepDefault,
            onSleepFade = viewModel::setSleepFade,
            onSleepShake = viewModel::setSleepShake,
            onAutoSleep = viewModel::setAutoSleep,
            onAutoSleepFrom = viewModel::setAutoSleepFrom,
            onAutoSleepUntil = viewModel::setAutoSleepUntil,
            onSkipIntro = viewModel::setSkipIntro,
            onSkipOutro = viewModel::setSkipOutro,
            onNotificationBookmark = viewModel::setNotificationBookmark,
            onWatchFolders = viewModel::setWatchFolders,
            onBackupSchedule = { schedule ->
                if (schedule != BackupSchedule.OFF && state.automation.backupFolderUri == null) {
                    pendingSchedule = schedule
                    folderLauncher.launch(null)
                } else {
                    viewModel.setBackupSchedule(schedule)
                }
            },
            onBackupFolder = {
                pendingSchedule = state.automation.backupSchedule.takeIf { it != BackupSchedule.OFF } ?: BackupSchedule.WEEKLY
                folderLauncher.launch(null)
            },
            onExport = { exportLauncher.launch(backupFileName()) },
            onImport = { confirmImport = true },
        ),
    )
    if (confirmImport) {
        ConfirmDialog(
            title = stringResource(R.string.settings_import_title),
            body = stringResource(R.string.settings_import_body),
            confirmText = stringResource(R.string.settings_import_choose),
            onConfirm = {
                confirmImport = false
                importLauncher.launch(arrayOf(BACKUP_MIME, "application/octet-stream", "text/plain"))
            },
            onDismiss = { confirmImport = false },
        )
    }
}

private const val BACKUP_MIME = "application/json"

private fun backupFileName(): String =
    "chapter-backup-" + java.time.LocalDate.now().toString() + ".json"

private fun BackupEvent.message(resources: android.content.res.Resources): String = when (this) {
    BackupEvent.Exported -> resources.getString(R.string.settings_export_done)
    is BackupEvent.Imported -> if (result.booksMissing == 0) {
        resources.getQuantityString(R.plurals.settings_import_done, result.booksMatched, result.booksMatched)
    } else {
        resources.getString(R.string.settings_import_done_partial, result.booksMatched, result.booksMissing)
    }
    BackupEvent.NotABackup -> resources.getString(R.string.settings_import_not_backup)
    BackupEvent.Failed -> resources.getString(R.string.settings_backup_failed)
}

internal enum class SettingsDialog {
    THEME, SPEED, SKIP_BACK, SKIP_FORWARD, REWIND, SLEEP_DEFAULT, VOICE_BOOST,
    EQUALIZER, SKIP_INTRO, SKIP_OUTRO, AUTO_SLEEP_FROM, AUTO_SLEEP_UNTIL, BACKUP_SCHEDULE,
}

@Composable
internal fun SettingsScreen(
    state: SettingsUiState,
    navigation: SettingsNavigation,
    callbacks: SettingsCallbacks,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    /** Home servers group; supplied by the route (it has its own ViewModel). */
    servers: @Composable () -> Unit = {},
) {
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    val open = { d: SettingsDialog -> dialog = d }
    val bottom = bottomContentPadding(extra = 0.dp)

    LargeTitleScaffold(
        title = stringResource(R.string.settings_title),
        onNavigateUp = navigation.onBack,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottom + 24.dp),
        ) {
            item("library") { LibraryGroup(state, navigation, callbacks) }
            item("servers") { servers() }
            item("playback") { PlaybackGroup(state, callbacks, open) }
            item("sound") { SoundGroup(state, callbacks, open) }
            item("sleep") { SleepGroup(state, callbacks, open) }
            item("display") { DisplayGroup(state, callbacks, open) }
            item("data") { DataGroup(state, navigation, callbacks, open) }
            item("about") { AboutGroup(navigation) }
        }
    }
    SettingsDialogs(dialog, state, callbacks, onDismiss = { dialog = null }, onDismissThen = { dialog = it })
}

@Composable
private fun LibraryGroup(state: SettingsUiState, navigation: SettingsNavigation, callbacks: SettingsCallbacks) {
    CardGroup(header = stringResource(R.string.settings_section_library)) {
        row { ListRow(stringResource(R.string.settings_library_folders), summary = stringResource(R.string.settings_library_folders_summary), onClick = navigation.onOpenLibraryFolders) }
        row { ListRow(stringResource(R.string.settings_manage_tabs), summary = stringResource(R.string.settings_manage_tabs_summary), onClick = navigation.onOpenManageTabs) }
        row { ListRow(stringResource(R.string.settings_hidden_books), summary = stringResource(R.string.settings_hidden_books_summary), onClick = navigation.onOpenHiddenBooks) }
        row { ListRow(stringResource(R.string.settings_rescan_now), summary = stringResource(R.string.settings_rescan_now_summary), onClick = callbacks.onRescan) }
        row { SwitchRow(stringResource(R.string.settings_rescan_on_start), state.rescanOnStart, callbacks.onRescanOnStart, summary = stringResource(R.string.settings_rescan_on_start_summary)) }
        row { SwitchRow(stringResource(R.string.settings_watch_folders), state.automation.watchFolders, callbacks.onWatchFolders, summary = stringResource(R.string.settings_watch_folders_summary)) }
    }
}

@Composable
private fun PlaybackGroup(state: SettingsUiState, callbacks: SettingsCallbacks, open: (SettingsDialog) -> Unit) {
    val playback = state.playback
    CardGroup(header = stringResource(R.string.settings_section_playback)) {
        row { ListRow(stringResource(R.string.settings_playback_speed), summary = speedLabel(playback.defaultSpeed), summaryIsValue = true, onClick = { open(SettingsDialog.SPEED) }) }
        row { ListRow(stringResource(R.string.settings_skip_back), summary = secondsLabel(playback.skipBackMs), summaryIsValue = true, onClick = { open(SettingsDialog.SKIP_BACK) }) }
        row { ListRow(stringResource(R.string.settings_skip_forward), summary = secondsLabel(playback.skipForwardMs), summaryIsValue = true, onClick = { open(SettingsDialog.SKIP_FORWARD) }) }
        row {
            ListRow(
                stringResource(R.string.settings_playback_rewind),
                summary = rewindLabel(RewindOption.of(playback)),
                summaryIsValue = true,
                onClick = { open(SettingsDialog.REWIND) },
            )
        }
        row { ListRow(stringResource(R.string.settings_skip_intro), summary = introLabel(state.automation.skipIntroSeconds), summaryIsValue = true, onClick = { open(SettingsDialog.SKIP_INTRO) }) }
        row { ListRow(stringResource(R.string.settings_skip_outro), summary = introLabel(state.automation.skipOutroSeconds), summaryIsValue = true, onClick = { open(SettingsDialog.SKIP_OUTRO) }) }
        row {
            SwitchRow(
                stringResource(R.string.settings_notification_bookmark),
                state.automation.notificationBookmark,
                callbacks.onNotificationBookmark,
                summary = stringResource(R.string.settings_notification_bookmark_summary),
            )
        }
        row {
            SwitchRow(
                stringResource(R.string.settings_external_start),
                playback.allowExternalStart,
                callbacks.onAllowExternalStart,
                summary = stringResource(R.string.settings_external_start_summary),
            )
        }
    }
}

@Composable
private fun SoundGroup(state: SettingsUiState, callbacks: SettingsCallbacks, open: (SettingsDialog) -> Unit) {
    val playback = state.playback
    CardGroup(header = stringResource(R.string.settings_section_sound)) {
        row { SwitchRow(stringResource(R.string.settings_skip_silence), playback.skipSilence, callbacks.onSkipSilence, summary = stringResource(R.string.settings_skip_silence_summary)) }
        row {
            ListRow(
                stringResource(R.string.settings_voice_boost),
                summary = boostLabel(playback.voiceBoostDb, LocalResources.current),
                summaryIsValue = true,
                onClick = { open(SettingsDialog.VOICE_BOOST) },
            )
        }
        row { SwitchRow(stringResource(R.string.settings_mono), playback.monoAudio, callbacks.onMonoAudio, summary = stringResource(R.string.settings_mono_summary)) }
        row {
            ListRow(
                stringResource(R.string.settings_equalizer),
                summary = stringResource(playback.equalizer.labelRes),
                summaryIsValue = true,
                onClick = { open(SettingsDialog.EQUALIZER) },
            )
        }
    }
}

private fun boostLabel(db: Int, resources: android.content.res.Resources): String =
    if (db == 0) resources.getString(R.string.settings_voice_boost_off) else resources.getString(R.string.settings_voice_boost_db, db)

@Composable
private fun SleepGroup(state: SettingsUiState, callbacks: SettingsCallbacks, open: (SettingsDialog) -> Unit) {
    val sleep = state.sleep
    val auto = state.automation
    CardGroup(header = stringResource(R.string.settings_section_sleep)) {
        row {
            ListRow(
                stringResource(R.string.settings_sleep_default),
                summary = pluralStringResource(R.plurals.settings_minutes, sleep.defaultMinutes, sleep.defaultMinutes),
                summaryIsValue = true,
                onClick = { open(SettingsDialog.SLEEP_DEFAULT) },
            )
        }
        row {
            SwitchRow(stringResource(R.string.settings_sleep_fade), sleep.fadeOut, callbacks.onSleepFade, summary = stringResource(R.string.settings_sleep_fade_summary))
        }
        row {
            SwitchRow(stringResource(R.string.settings_sleep_shake), sleep.shakeToExtend, callbacks.onSleepShake, summary = stringResource(R.string.settings_sleep_shake_summary))
        }
        row { SwitchRow(stringResource(R.string.settings_auto_sleep), auto.autoSleep, callbacks.onAutoSleep, summary = stringResource(R.string.settings_auto_sleep_summary)) }
        row {
            ListRow(
                stringResource(R.string.settings_auto_sleep_hours),
                summary = stringResource(R.string.settings_auto_sleep_range, timeLabel(auto.autoSleepFromMinute), timeLabel(auto.autoSleepUntilMinute)),
                summaryIsValue = true,
                enabled = auto.autoSleep,
                onClick = { open(SettingsDialog.AUTO_SLEEP_FROM) },
            )
        }
    }
}

@Composable
private fun DisplayGroup(state: SettingsUiState, callbacks: SettingsCallbacks, open: (SettingsDialog) -> Unit) {
    val display = state.display
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    CardGroup(header = stringResource(R.string.settings_section_display)) {
        row { ListRow(stringResource(R.string.settings_theme), summary = stringResource(display.themeMode.labelRes), summaryIsValue = true, onClick = { open(SettingsDialog.THEME) }) }
        row {
            SwitchRow(
                title = stringResource(R.string.settings_true_black),
                summary = stringResource(R.string.settings_true_black_summary),
                checked = display.trueBlack,
                onCheckedChange = callbacks.onTrueBlack,
                enabled = display.themeMode != ThemeMode.LIGHT,
            )
        }
        row {
            SwitchRow(
                title = stringResource(R.string.settings_dynamic_color),
                summary = stringResource(R.string.settings_dynamic_color_summary),
                checked = display.dynamicColor && dynamicSupported,
                onCheckedChange = callbacks.onDynamicColor,
                enabled = dynamicSupported,
            )
        }
        row {
            SwitchRow(
                title = stringResource(R.string.settings_black_stage),
                summary = stringResource(R.string.settings_black_stage_summary),
                checked = display.blackStage,
                onCheckedChange = callbacks.onBlackStage,
            )
        }
        row {
            SwitchRow(
                title = stringResource(R.string.settings_open_on_library),
                summary = stringResource(R.string.settings_open_on_library_summary),
                checked = display.openOnLibrary,
                onCheckedChange = callbacks.onOpenOnLibrary,
            )
        }
    }
}

@Composable
private fun DataGroup(state: SettingsUiState, navigation: SettingsNavigation, callbacks: SettingsCallbacks, open: (SettingsDialog) -> Unit) {
    val auto = state.automation
    CardGroup(header = stringResource(R.string.settings_section_data)) {
        row {
            ListRow(
                stringResource(R.string.settings_auto_backup),
                summary = stringResource(auto.backupSchedule.labelRes),
                summaryIsValue = true,
                onClick = { open(SettingsDialog.BACKUP_SCHEDULE) },
            )
        }
        if (auto.backupSchedule != BackupSchedule.OFF) {
            row {
                ListRow(
                    stringResource(R.string.settings_backup_folder),
                    summary = backupFolderSummary(auto),
                    onClick = callbacks.onBackupFolder,
                )
            }
        }
        row { ListRow(stringResource(R.string.settings_export), summary = stringResource(R.string.settings_export_summary), onClick = callbacks.onExport) }
        row { ListRow(stringResource(R.string.settings_import), summary = stringResource(R.string.settings_import_summary), onClick = callbacks.onImport) }
    }
}

private const val PRIVACY_POLICY_URL = "https://nikhil914.github.io/chapter/privacy/"

@Composable
private fun AboutGroup(navigation: SettingsNavigation) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    CardGroup(header = stringResource(R.string.settings_section_about)) {
        row { ListRow(stringResource(R.string.settings_version), summary = version, summaryIsValue = true) }
        row { ListRow(stringResource(R.string.settings_licences), onClick = navigation.onOpenLicences) }
        row {
            ListRow(
                stringResource(R.string.settings_privacy),
                summary = stringResource(R.string.settings_privacy_summary),
                onClick = { runCatching { uriHandler.openUri(PRIVACY_POLICY_URL) } },
            )
        }
    }
}

@Composable
private fun SettingsDialogs(
    dialog: SettingsDialog?,
    state: SettingsUiState,
    callbacks: SettingsCallbacks,
    onDismiss: () -> Unit,
    onDismissThen: (SettingsDialog) -> Unit,
) {
    val resources = LocalResources.current
    fun <T> pick(action: (T) -> Unit): (T) -> Unit = { action(it); onDismiss() }
    when (dialog) {
        null -> Unit
        SettingsDialog.THEME -> RadioDialog(
            title = stringResource(R.string.settings_theme),
            options = ThemeMode.entries,
            selected = state.display.themeMode,
            label = { resources.getString(it.labelRes) },
            onSelect = pick(callbacks.onThemeMode),
            onDismiss = onDismiss,
        )
        SettingsDialog.SPEED -> RadioDialog(
            title = stringResource(R.string.settings_playback_speed),
            options = SettingsViewModel.SPEEDS,
            selected = state.playback.defaultSpeed,
            label = { resources.getString(R.string.settings_speed_value, formatSpeed(it)) },
            onSelect = pick(callbacks.onDefaultSpeed),
            onDismiss = onDismiss,
        )
        SettingsDialog.SKIP_BACK -> RadioDialog(
            title = stringResource(R.string.settings_skip_back),
            options = SettingsViewModel.SKIP_SECONDS.map { it * 1_000L },
            selected = state.playback.skipBackMs,
            label = { resources.getQuantityString(R.plurals.settings_seconds, (it / 1_000).toInt(), (it / 1_000).toInt()) },
            onSelect = pick(callbacks.onSkipBack),
            onDismiss = onDismiss,
        )
        SettingsDialog.SKIP_FORWARD -> RadioDialog(
            title = stringResource(R.string.settings_skip_forward),
            options = SettingsViewModel.SKIP_SECONDS.map { it * 1_000L },
            selected = state.playback.skipForwardMs,
            label = { resources.getQuantityString(R.plurals.settings_seconds, (it / 1_000).toInt(), (it / 1_000).toInt()) },
            onSelect = pick(callbacks.onSkipForward),
            onDismiss = onDismiss,
        )
        SettingsDialog.REWIND -> RadioDialog(
            title = stringResource(R.string.settings_playback_rewind),
            options = RewindOption.entries,
            selected = RewindOption.of(state.playback),
            label = { rewindText(it, resources) },
            onSelect = pick(callbacks.onAutoRewind),
            onDismiss = onDismiss,
            footer = stringResource(R.string.settings_rewind_smart_explained),
        )
        SettingsDialog.VOICE_BOOST -> RadioDialog(
            title = stringResource(R.string.settings_voice_boost),
            options = com.audio.nplayer.core.model.PlaybackSettings.VOICE_BOOST_STEPS,
            selected = state.playback.voiceBoostDb,
            label = { boostLabel(it, resources) },
            onSelect = pick(callbacks.onVoiceBoost),
            onDismiss = onDismiss,
            footer = stringResource(R.string.settings_voice_boost_footer),
        )
        SettingsDialog.EQUALIZER -> RadioDialog(
            title = stringResource(R.string.settings_equalizer),
            options = EqualizerPreset.entries,
            selected = state.playback.equalizer,
            label = { resources.getString(it.labelRes) },
            onSelect = pick(callbacks.onEqualizer),
            onDismiss = onDismiss,
            footer = stringResource(R.string.settings_equalizer_footer),
        )
        SettingsDialog.SKIP_INTRO -> RadioDialog(
            title = stringResource(R.string.settings_skip_intro),
            options = AutomationSettings.INTRO_OUTRO_STEPS,
            selected = state.automation.skipIntroSeconds,
            label = { introText(it, resources) },
            onSelect = pick(callbacks.onSkipIntro),
            onDismiss = onDismiss,
            footer = stringResource(R.string.settings_skip_intro_footer),
        )
        SettingsDialog.SKIP_OUTRO -> RadioDialog(
            title = stringResource(R.string.settings_skip_outro),
            options = AutomationSettings.INTRO_OUTRO_STEPS,
            selected = state.automation.skipOutroSeconds,
            label = { introText(it, resources) },
            onSelect = pick(callbacks.onSkipOutro),
            onDismiss = onDismiss,
            footer = stringResource(R.string.settings_skip_outro_footer),
        )
        SettingsDialog.AUTO_SLEEP_FROM -> RadioDialog(
            title = stringResource(R.string.settings_auto_sleep_from),
            options = SettingsViewModel.AUTO_SLEEP_FROM,
            selected = state.automation.autoSleepFromMinute,
            label = ::timeText,
            onSelect = { callbacks.onAutoSleepFrom(it); onDismissThen(SettingsDialog.AUTO_SLEEP_UNTIL) },
            onDismiss = onDismiss,
        )
        SettingsDialog.AUTO_SLEEP_UNTIL -> RadioDialog(
            title = stringResource(R.string.settings_auto_sleep_until),
            options = SettingsViewModel.AUTO_SLEEP_UNTIL,
            selected = state.automation.autoSleepUntilMinute,
            label = ::timeText,
            onSelect = pick(callbacks.onAutoSleepUntil),
            onDismiss = onDismiss,
        )
        SettingsDialog.BACKUP_SCHEDULE -> RadioDialog(
            title = stringResource(R.string.settings_auto_backup),
            options = BackupSchedule.entries,
            selected = state.automation.backupSchedule,
            label = { resources.getString(it.labelRes) },
            onSelect = pick(callbacks.onBackupSchedule),
            onDismiss = onDismiss,
            footer = stringResource(R.string.settings_auto_backup_footer),
        )
        SettingsDialog.SLEEP_DEFAULT -> RadioDialog(
            title = stringResource(R.string.settings_sleep_default),
            options = SleepSettings.PRESET_MINUTES,
            selected = state.sleep.defaultMinutes,
            label = { resources.getQuantityString(R.plurals.settings_minutes, it, it) },
            onSelect = pick(callbacks.onSleepDefault),
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun introLabel(seconds: Int): String = introText(seconds, LocalResources.current)

private fun introText(seconds: Int, resources: android.content.res.Resources): String =
    if (seconds == 0) resources.getString(R.string.settings_off) else resources.getQuantityString(R.plurals.settings_seconds, seconds, seconds)

/** Minutes after midnight in the user's 12/24-hour style. */
internal fun timeText(minute: Int): String =
    java.time.LocalTime.of(minute / 60, minute % 60).format(java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT))

@Composable
private fun timeLabel(minute: Int): String = timeText(minute)

@Composable
private fun backupFolderSummary(auto: AutomationSettings): String {
    val folder = auto.backupFolderUri?.let { android.net.Uri.parse(it).lastPathSegment?.substringAfterLast(':')?.ifBlank { null } }
        ?: return stringResource(R.string.settings_backup_folder_none)
    if (auto.lastBackupAt == 0L) return stringResource(R.string.settings_backup_folder_never, folder)
    val date = java.time.Instant.ofEpochMilli(auto.lastBackupAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        .format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM))
    return stringResource(R.string.settings_backup_folder_last, folder, date)
}

internal val EqualizerPreset.labelRes: Int
    get() = when (this) {
        EqualizerPreset.OFF -> R.string.settings_off
        EqualizerPreset.VOICE_CLARITY -> R.string.settings_eq_voice
        EqualizerPreset.BASS_CUT -> R.string.settings_eq_bass_cut
        EqualizerPreset.CAR -> R.string.settings_eq_car
        EqualizerPreset.LESS_HISS -> R.string.settings_eq_less_hiss
    }

internal val BackupSchedule.labelRes: Int
    get() = when (this) {
        BackupSchedule.OFF -> R.string.settings_off
        BackupSchedule.DAILY -> R.string.settings_backup_daily
        BackupSchedule.WEEKLY -> R.string.settings_backup_weekly
    }

@Composable
private fun speedLabel(speed: Float) = stringResource(R.string.settings_speed_value, formatSpeed(speed))

@Composable
private fun secondsLabel(ms: Long): String {
    val s = (ms / 1_000).toInt()
    return pluralStringResource(R.plurals.settings_seconds, s, s)
}

@Composable
private fun rewindLabel(option: RewindOption): String = rewindText(option, LocalResources.current)

private fun rewindText(option: RewindOption, resources: android.content.res.Resources): String = when (option) {
    RewindOption.SMART -> resources.getString(R.string.settings_rewind_smart)
    RewindOption.OFF -> resources.getString(R.string.settings_rewind_off)
    else -> resources.getString(R.string.settings_rewind_fixed, (option.fixedMs / 1_000).toInt())
}

/** "1.25", "1.5", "2" — no trailing zeros. */
internal fun formatSpeed(speed: Float): String =
    java.math.BigDecimal(speed.toDouble()).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

internal val ThemeMode.labelRes: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }

@PreviewLightDark
@Composable
private fun SettingsPreview() {
    ChapterTheme { SettingsScreen(SettingsUiState(), SettingsNavigation(), SettingsCallbacks()) }
}

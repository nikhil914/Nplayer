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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.ConfirmDialog
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.component.SwitchRow
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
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
    val onDynamicColor: (Boolean) -> Unit = {},
    val onDefaultSpeed: (Float) -> Unit = {},
    val onSkipBack: (Long) -> Unit = {},
    val onSkipForward: (Long) -> Unit = {},
    val onAutoRewind: (RewindOption) -> Unit = {},
    val onAllowExternalStart: (Boolean) -> Unit = {},
    val onSkipSilence: (Boolean) -> Unit = {},
    val onVoiceBoost: (Int) -> Unit = {},
    val onMonoAudio: (Boolean) -> Unit = {},
    val onSleepDefault: (Int) -> Unit = {},
    val onSleepFade: (Boolean) -> Unit = {},
    val onSleepShake: (Boolean) -> Unit = {},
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
    SettingsScreen(
        state = state,
        snackbar = snackbar,
        navigation = navigation,
        callbacks = SettingsCallbacks(
            onRescan = viewModel::rescan,
            onRescanOnStart = viewModel::setRescanOnStart,
            onThemeMode = viewModel::setThemeMode,
            onTrueBlack = viewModel::setTrueBlack,
            onDynamicColor = viewModel::setDynamicColor,
            onDefaultSpeed = viewModel::setDefaultSpeed,
            onSkipBack = viewModel::setSkipBack,
            onSkipForward = viewModel::setSkipForward,
            onAutoRewind = viewModel::setAutoRewind,
            onAllowExternalStart = viewModel::setAllowExternalStart,
            onSkipSilence = viewModel::setSkipSilence,
            onVoiceBoost = viewModel::setVoiceBoost,
            onMonoAudio = viewModel::setMonoAudio,
            onSleepDefault = viewModel::setSleepDefault,
            onSleepFade = viewModel::setSleepFade,
            onSleepShake = viewModel::setSleepShake,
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

internal enum class SettingsDialog { THEME, SPEED, SKIP_BACK, SKIP_FORWARD, REWIND, SLEEP_DEFAULT, VOICE_BOOST }

@Composable
internal fun SettingsScreen(
    state: SettingsUiState,
    navigation: SettingsNavigation,
    callbacks: SettingsCallbacks,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    val open = { d: SettingsDialog -> dialog = d }
    val bottom = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()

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
            item("playback") { PlaybackGroup(state, callbacks, open) }
            item("sound") { SoundGroup(state, callbacks, open) }
            item("sleep") { SleepGroup(state.sleep, callbacks, open) }
            item("display") { DisplayGroup(state, callbacks, open) }
            item("data") { DataGroup(navigation, callbacks) }
            item("about") { AboutGroup(navigation) }
        }
    }
    SettingsDialogs(dialog, state, callbacks, onDismiss = { dialog = null })
}

@Composable
private fun LibraryGroup(state: SettingsUiState, navigation: SettingsNavigation, callbacks: SettingsCallbacks) {
    CardGroup(header = stringResource(R.string.settings_section_library)) {
        row { ListRow(stringResource(R.string.settings_library_folders), summary = stringResource(R.string.settings_library_folders_summary), onClick = navigation.onOpenLibraryFolders) }
        row { ListRow(stringResource(R.string.settings_manage_tabs), summary = stringResource(R.string.settings_manage_tabs_summary), onClick = navigation.onOpenManageTabs) }
        row { ListRow(stringResource(R.string.settings_hidden_books), summary = stringResource(R.string.settings_hidden_books_summary), onClick = navigation.onOpenHiddenBooks) }
        row { ListRow(stringResource(R.string.settings_rescan_now), summary = stringResource(R.string.settings_rescan_now_summary), onClick = callbacks.onRescan) }
        row { SwitchRow(stringResource(R.string.settings_rescan_on_start), state.rescanOnStart, callbacks.onRescanOnStart, summary = stringResource(R.string.settings_rescan_on_start_summary)) }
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
    }
}

private fun boostLabel(db: Int, resources: android.content.res.Resources): String =
    if (db == 0) resources.getString(R.string.settings_voice_boost_off) else resources.getString(R.string.settings_voice_boost_db, db)

@Composable
private fun SleepGroup(sleep: SleepSettings, callbacks: SettingsCallbacks, open: (SettingsDialog) -> Unit) {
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
    }
}

@Composable
private fun DataGroup(navigation: SettingsNavigation, callbacks: SettingsCallbacks) {
    CardGroup(header = stringResource(R.string.settings_section_data)) {
        row { ListRow(stringResource(R.string.settings_export), summary = stringResource(R.string.settings_export_summary), onClick = callbacks.onExport) }
        row { ListRow(stringResource(R.string.settings_import), summary = stringResource(R.string.settings_import_summary), onClick = callbacks.onImport) }
        row { ListRow(stringResource(R.string.settings_stats), summary = stringResource(R.string.settings_stats_summary), onClick = navigation.onOpenStats) }
    }
}

@Composable
private fun AboutGroup(navigation: SettingsNavigation) {
    val context = LocalContext.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    CardGroup(header = stringResource(R.string.settings_section_about)) {
        row { ListRow(stringResource(R.string.settings_version), summary = version, summaryIsValue = true) }
        row { ListRow(stringResource(R.string.settings_licences), onClick = navigation.onOpenLicences) }
        row { ListRow(stringResource(R.string.settings_privacy), summary = stringResource(R.string.settings_privacy_summary)) }
    }
}

@Composable
private fun SettingsDialogs(dialog: SettingsDialog?, state: SettingsUiState, callbacks: SettingsCallbacks, onDismiss: () -> Unit) {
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

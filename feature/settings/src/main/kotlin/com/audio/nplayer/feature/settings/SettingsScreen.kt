package com.audio.nplayer.feature.settings

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.component.SwitchRow
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.DisplaySettings
import com.audio.nplayer.core.model.ThemeMode

@Composable
internal fun SettingsRoute(onBack: () -> Unit, onOpenLibraryFolders: () -> Unit, onOpenHiddenBooks: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val display by viewModel.display.collectAsStateWithLifecycle()
    SettingsScreen(
        display = display,
        onBack = onBack,
        onOpenLibraryFolders = onOpenLibraryFolders,
        onOpenHiddenBooks = onOpenHiddenBooks,
        onRescan = viewModel::rescan,
        onThemeMode = viewModel::setThemeMode,
        onTrueBlack = viewModel::setTrueBlack,
        onDynamicColor = viewModel::setDynamicColor,
    )
}

@Composable
internal fun SettingsScreen(
    display: DisplaySettings,
    onBack: () -> Unit,
    onOpenLibraryFolders: () -> Unit,
    onOpenHiddenBooks: () -> Unit,
    onRescan: () -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onTrueBlack: (Boolean) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
) {
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    val comingSoon = stringResource(R.string.settings_coming_soon)
    val bottom = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()

    LargeTitleScaffold(title = stringResource(R.string.settings_title), onNavigateUp = onBack) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottom + 24.dp),
        ) {
            item("library") {
                CardGroup(header = stringResource(R.string.settings_section_library)) {
                    row { ListRow(stringResource(R.string.settings_library_folders), summary = stringResource(R.string.settings_library_folders_summary), onClick = onOpenLibraryFolders) }
                    row { ListRow(stringResource(R.string.settings_hidden_books), summary = stringResource(R.string.settings_hidden_books_summary), onClick = onOpenHiddenBooks) }
                    row { ListRow(stringResource(R.string.settings_rescan_now), summary = stringResource(R.string.settings_rescan_now_summary), onClick = onRescan) }
                    row { ListRow(stringResource(R.string.settings_manage_tabs), summary = stringResource(R.string.settings_manage_tabs_summary), enabled = false) }
                }
            }
            item("playback") {
                CardGroup(header = stringResource(R.string.settings_section_playback)) {
                    row { ListRow(stringResource(R.string.settings_playback_speed), summary = stringResource(R.string.settings_playback_speed_summary), summaryIsValue = true, enabled = false) }
                    row { ListRow(stringResource(R.string.settings_playback_skip), summary = stringResource(R.string.settings_playback_skip_summary), summaryIsValue = true, enabled = false) }
                    row { ListRow(stringResource(R.string.settings_playback_rewind), summary = stringResource(R.string.settings_playback_rewind_summary), summaryIsValue = true, enabled = false) }
                }
            }
            item("sleep") {
                CardGroup(header = stringResource(R.string.settings_section_sleep)) {
                    row { ListRow(stringResource(R.string.settings_sleep_default), summary = comingSoon, enabled = false) }
                    row { ListRow(stringResource(R.string.settings_sleep_shake), summary = comingSoon, enabled = false) }
                }
            }
            item("display") {
                DisplayGroup(display, onOpenTheme = { showThemeDialog = true }, onTrueBlack = onTrueBlack, onDynamicColor = onDynamicColor)
            }
            item("data") {
                CardGroup(header = stringResource(R.string.settings_section_data)) {
                    row { ListRow(stringResource(R.string.settings_export), summary = stringResource(R.string.settings_export_summary), enabled = false) }
                    row { ListRow(stringResource(R.string.settings_stats), summary = comingSoon, enabled = false) }
                }
            }
            item("about") { AboutGroup() }
        }
    }

    if (showThemeDialog) {
        ThemeDialog(
            current = display.themeMode,
            onSelect = {
                onThemeMode(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false },
        )
    }
}

@Composable
private fun DisplayGroup(
    display: DisplaySettings,
    onOpenTheme: () -> Unit,
    onTrueBlack: (Boolean) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
) {
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    CardGroup(header = stringResource(R.string.settings_section_display)) {
        row { ListRow(stringResource(R.string.settings_theme), summary = stringResource(display.themeMode.labelRes), summaryIsValue = true, onClick = onOpenTheme) }
        row {
            SwitchRow(
                title = stringResource(R.string.settings_true_black),
                summary = stringResource(R.string.settings_true_black_summary),
                checked = display.trueBlack,
                onCheckedChange = onTrueBlack,
                enabled = display.themeMode != ThemeMode.LIGHT,
            )
        }
        row {
            SwitchRow(
                title = stringResource(R.string.settings_dynamic_color),
                summary = stringResource(R.string.settings_dynamic_color_summary),
                checked = display.dynamicColor && dynamicSupported,
                onCheckedChange = onDynamicColor,
                enabled = dynamicSupported,
            )
        }
    }
}

@Composable
private fun AboutGroup() {
    val context = LocalContext.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    CardGroup(header = stringResource(R.string.settings_section_about)) {
        row { ListRow(stringResource(R.string.settings_version), summary = version, summaryIsValue = true) }
        row { ListRow(stringResource(R.string.settings_licences), enabled = false) }
        row { ListRow(stringResource(R.string.settings_privacy), summary = stringResource(R.string.settings_privacy_summary)) }
    }
}

@Composable
private fun ThemeDialog(current: ThemeMode, onSelect: (ThemeMode) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ChapterTheme.shapes.dialog,
        containerColor = ChapterTheme.colors.sheet,
        title = { Text(stringResource(R.string.settings_theme), style = ChapterTheme.typography.topBarTitle) },
        text = {
            Column(Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .selectable(selected = mode == current, role = Role.RadioButton, onClick = { onSelect(mode) }),
                    ) {
                        RadioButton(
                            selected = mode == current,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = ChapterTheme.colors.accent),
                        )
                        Text(stringResource(mode.labelRes), style = ChapterTheme.typography.body, modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_cancel), color = ChapterTheme.colors.accent)
            }
        },
    )
}

private val ThemeMode.labelRes: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }

@PreviewLightDark
@Composable
private fun SettingsPreview() {
    ChapterTheme { SettingsScreen(DisplaySettings(), {}, {}, {}, {}, {}, {}, {}) }
}

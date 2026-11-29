package com.audio.nplayer.feature.settings.folders

import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.component.SwitchRow
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.LibraryRoot
import com.audio.nplayer.core.model.LibraryRootType
import com.audio.nplayer.feature.settings.R

@Composable
internal fun LibraryFoldersRoute(onBack: () -> Unit, viewModel: LibraryFoldersViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { viewModel.addFolder(it.toString()) }
    }
    val requestStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.onDeviceStoragePermission(it)
    }
    LibraryFoldersScreen(
        state = state,
        onBack = onBack,
        onAddFolder = { pickFolder.launch(null) },
        onReconnect = { root -> pickFolder.launch(root.uri.toUri()) },
        onRemove = viewModel::remove,
        onDeviceStorage = { enable ->
            if (enable) requestStorage.launch(viewModel.deviceStoragePermission) else viewModel.disableDeviceStorage()
        },
    )
}

@Composable
internal fun LibraryFoldersScreen(
    state: LibraryFoldersUiState,
    onBack: () -> Unit,
    onAddFolder: () -> Unit,
    onReconnect: (LibraryRoot) -> Unit,
    onRemove: (LibraryRoot) -> Unit,
    onDeviceStorage: (Boolean) -> Unit,
) {
    var pendingRemoval by remember { mutableStateOf<LibraryRoot?>(null) }
    val bottom = bottomContentPadding(extra = 0.dp)

    LargeTitleScaffold(title = stringResource(R.string.folders_title), onNavigateUp = onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottom + 24.dp)) {
            item("folders") {
                CardGroup(header = stringResource(R.string.folders_section_folders)) {
                    state.folders.forEach { root -> row { FolderRow(root, onReconnect, onRemove = { pendingRemoval = it }) } }
                    row {
                        ListRow(
                            title = stringResource(R.string.folders_add),
                            summary = stringResource(R.string.folders_add_summary),
                            leadingIcon = ChapterIcons.Add,
                            onClick = onAddFolder,
                        )
                    }
                }
            }
            item("device") {
                CardGroup(header = stringResource(R.string.folders_section_device)) {
                    row {
                        SwitchRow(
                            title = stringResource(R.string.folders_device_storage),
                            summary = stringResource(
                                when {
                                    state.permissionDenied -> R.string.folders_device_storage_denied
                                    state.deviceStorage?.accessLost == true -> R.string.folders_access_lost
                                    else -> R.string.folders_device_storage_summary
                                },
                            ),
                            checked = state.deviceStorage != null,
                            onCheckedChange = onDeviceStorage,
                            leadingIcon = ChapterIcons.Storage,
                        )
                    }
                }
            }
        }
    }

    pendingRemoval?.let { root ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            shape = ChapterTheme.shapes.dialog,
            containerColor = ChapterTheme.colors.sheet,
            title = { Text(stringResource(R.string.folders_remove_title), style = ChapterTheme.typography.topBarTitle) },
            text = { Text(stringResource(R.string.folders_remove_body, root.displayName), style = ChapterTheme.typography.body) },
            confirmButton = {
                TextButton(onClick = { onRemove(root); pendingRemoval = null }) {
                    Text(stringResource(R.string.folders_remove_confirm), color = ChapterTheme.colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) {
                    Text(stringResource(R.string.settings_cancel), color = ChapterTheme.colors.accentText)
                }
            },
        )
    }
}

@Composable
private fun FolderRow(root: LibraryRoot, onReconnect: (LibraryRoot) -> Unit, onRemove: (LibraryRoot) -> Unit) {
    ListRow(
        title = root.displayName,
        summary = stringResource(if (root.accessLost) R.string.folders_access_lost else R.string.folders_ok),
        summaryIsValue = root.accessLost,
        leadingIcon = ChapterIcons.Folder,
        onClick = if (root.accessLost) ({ onReconnect(root) }) else null,
    ) {
        IconButton(onClick = { onRemove(root) }) {
            ChapterIconImage(
                ChapterIcons.Delete,
                contentDescription = stringResource(R.string.folders_remove, root.displayName),
                tint = ChapterTheme.colors.onSurfaceMuted,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun LibraryFoldersPreview() {
    ChapterTheme {
        LibraryFoldersScreen(
            state = LibraryFoldersUiState(
                folders = listOf(
                    LibraryRoot(1, "content://a", "Audiobooks", LibraryRootType.SAF_TREE, 0, accessLost = false),
                    LibraryRoot(2, "content://b", "SD card books", LibraryRootType.SAF_TREE, 0, accessLost = true),
                ),
            ),
            onBack = {}, onAddFolder = {}, onReconnect = {}, onRemove = {}, onDeviceStorage = {},
        )
    }
}

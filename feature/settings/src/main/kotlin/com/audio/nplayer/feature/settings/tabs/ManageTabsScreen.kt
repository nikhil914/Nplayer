package com.audio.nplayer.feature.settings.tabs

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.LibraryTab
import com.audio.nplayer.feature.settings.R

@Composable
internal fun ManageTabsRoute(onBack: () -> Unit, viewModel: ManageTabsViewModel = hiltViewModel()) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val visibleCount = rows.count { it.visible }
    LargeTitleScaffold(
        title = stringResource(R.string.tabs_title),
        onNavigateUp = onBack,
        actions = { TextButton(onClick = viewModel::reset) { Text(stringResource(R.string.tabs_reset), color = ChapterTheme.colors.accentText) } },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottomContentPadding())) {
            item("tabs") {
                CardGroup {
                    rows.forEachIndexed { index, row ->
                        row { TabRowItem(row, index, visibleCount, viewModel) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabRowItem(row: TabRow, index: Int, visibleCount: Int, viewModel: ManageTabsViewModel) {
    val name = stringResource(row.tab.labelRes)
    val isBooks = row.tab == LibraryTab.BOOKS
    ListRow(title = name, summary = if (isBooks) stringResource(R.string.tabs_always_shown) else null) {
        if (row.visible && !isBooks) {
            IconButton(onClick = { viewModel.move(row.tab, -1) }, enabled = index > 1) {
                ChapterIconImage(ChapterIcons.ExpandLess, contentDescription = stringResource(R.string.tabs_move_up, name))
            }
            IconButton(onClick = { viewModel.move(row.tab, 1) }, enabled = index < visibleCount - 1) {
                ChapterIconImage(ChapterIcons.ExpandMore, contentDescription = stringResource(R.string.tabs_move_down, name))
            }
        }
        Switch(
            checked = row.visible,
            onCheckedChange = if (isBooks) null else { checked -> viewModel.setVisible(row.tab, checked) },
            enabled = !isBooks,
            colors = SwitchDefaults.colors(
                checkedTrackColor = ChapterTheme.colors.accent,
                checkedThumbColor = ChapterTheme.colors.onAccent,
                uncheckedTrackColor = ChapterTheme.colors.progressTrack,
                uncheckedBorderColor = ChapterTheme.colors.progressTrack,
                uncheckedThumbColor = ChapterTheme.colors.card,
            ),
        )
    }
}

private val LibraryTab.labelRes: Int
    get() = when (this) {
        LibraryTab.BOOKS -> R.string.tabs_books
        LibraryTab.AUTHORS -> R.string.tabs_authors
        LibraryTab.NARRATORS -> R.string.tabs_narrators
        LibraryTab.SERIES -> R.string.tabs_series
        LibraryTab.PEOPLE -> R.string.tabs_people
        LibraryTab.GENRES -> R.string.tabs_genres
        LibraryTab.FOLDERS -> R.string.tabs_folders
        LibraryTab.COLLECTIONS -> R.string.tabs_collections
        LibraryTab.FILES -> R.string.tabs_files
    }

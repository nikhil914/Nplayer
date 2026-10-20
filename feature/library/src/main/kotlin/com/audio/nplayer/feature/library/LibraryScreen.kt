package com.audio.nplayer.feature.library

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.PillTabRow
import com.audio.nplayer.core.designsystem.component.TopBarAction
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.LibraryTab
import com.audio.nplayer.core.designsystem.R as DesignR

@Composable
internal fun LibraryRoute(
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onAddFolder: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LibraryScreen(
        state = state,
        onSelectTab = viewModel::selectTab,
        onOpenSearch = onOpenSearch,
        onOpenSettings = onOpenSettings,
        onAddFolder = onAddFolder,
    )
}

@Composable
internal fun LibraryScreen(
    state: LibraryUiState,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddFolder: () -> Unit,
) {
    LargeTitleScaffold(
        title = stringResource(R.string.library_title),
        actions = {
            TopBarAction(ChapterIcons.Search, stringResource(DesignR.string.cd_search), onOpenSearch)
            LibraryOverflowMenu(onOpenSettings = onOpenSettings)
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LibraryTabs(state = state, onSelectTab = onSelectTab, onAddFolder = onAddFolder)
        }
    }
}

@Composable
private fun LibraryTabs(
    state: LibraryUiState,
    onSelectTab: (LibraryTab) -> Unit,
    onAddFolder: () -> Unit,
) {
    val tabs = state.tabs
    val initialPage = tabs.indexOf(state.selectedTab).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialPage) { tabs.size }

    // Pager → ViewModel (swipe between tabs, One UI style).
    LaunchedEffect(pagerState, tabs) {
        snapshotFlow { pagerState.settledPage }.collect { page -> tabs.getOrNull(page)?.let(onSelectTab) }
    }
    // ViewModel → Pager (pill tapped).
    LaunchedEffect(state.selectedTab) {
        val target = tabs.indexOf(state.selectedTab)
        if (target >= 0 && target != pagerState.currentPage) pagerState.animateScrollToPage(target)
    }

    PillTabRow(
        labels = tabs.map { stringResource(it.labelRes) },
        selectedIndex = pagerState.currentPage,
        onSelect = { index -> onSelectTab(tabs[index]) },
    )
    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize(), key = { tabs[it].name }) { page ->
        LibraryTabPage(tab = tabs[page], onAddFolder = onAddFolder)
    }
}

@Composable
private fun LibraryTabPage(tab: LibraryTab, onAddFolder: () -> Unit) {
    val bottomInset = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues()
    // LazyColumn even when empty so scrolling still collapses the large title.
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomInset.calculateBottomPadding() + ChapterTheme.spacing.miniPlayerHeight),
    ) {
        item(key = "empty") {
            val tabLabel = stringResource(tab.labelRes)
            if (tab == LibraryTab.BOOKS) {
                EmptyState(
                    icon = ChapterIcons.AutoStories,
                    title = stringResource(R.string.library_empty_books_title),
                    body = stringResource(R.string.library_empty_books_body),
                    actionLabel = stringResource(R.string.library_add_folder),
                    onAction = onAddFolder,
                )
            } else {
                EmptyState(
                    icon = tab.icon,
                    title = stringResource(R.string.library_empty_tab_title),
                    body = stringResource(R.string.library_empty_tab_body, tabLabel),
                )
            }
        }
    }
}

@Composable
private fun LibraryOverflowMenu(onOpenSettings: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        TopBarAction(ChapterIcons.MoreVert, stringResource(DesignR.string.cd_more_options)) { expanded = true }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = ChapterTheme.shapes.dialog,
            containerColor = ChapterTheme.colors.sheet,
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_menu_settings), style = ChapterTheme.typography.body) },
                onClick = {
                    expanded = false
                    onOpenSettings()
                },
            )
        }
    }
}

@get:StringRes
internal val LibraryTab.labelRes: Int
    get() = when (this) {
        LibraryTab.BOOKS -> R.string.library_tab_books
        LibraryTab.AUTHORS -> R.string.library_tab_authors
        LibraryTab.NARRATORS -> R.string.library_tab_narrators
        LibraryTab.SERIES -> R.string.library_tab_series
        LibraryTab.GENRES -> R.string.library_tab_genres
        LibraryTab.FOLDERS -> R.string.library_tab_folders
        LibraryTab.COLLECTIONS -> R.string.library_tab_collections
        LibraryTab.FILES -> R.string.library_tab_files
    }

private val LibraryTab.icon: ChapterIcon
    get() = when (this) {
        LibraryTab.BOOKS -> ChapterIcons.AutoStories
        LibraryTab.AUTHORS -> ChapterIcons.Person
        LibraryTab.NARRATORS -> ChapterIcons.Mic
        LibraryTab.SERIES -> ChapterIcons.Stacks
        LibraryTab.GENRES -> ChapterIcons.Category
        LibraryTab.FOLDERS -> ChapterIcons.Folder
        LibraryTab.COLLECTIONS -> ChapterIcons.Collections
        LibraryTab.FILES -> ChapterIcons.AudioFile
    }

@PreviewLightDark
@Composable
private fun LibraryScreenPreview() {
    ChapterTheme {
        LibraryScreen(LibraryUiState(), {}, {}, {}, {})
    }
}

package com.audio.nplayer.feature.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.PillTabRow
import com.audio.nplayer.core.designsystem.component.TopBarAction
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.LibraryTab
import com.audio.nplayer.core.scanner.ScanState
import com.audio.nplayer.core.designsystem.R as DesignR

@Composable
internal fun LibraryRoute(
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBook: (Long) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { viewModel.addFolder(it.toString()) }
    }
    LibraryScreen(
        state = state,
        onSelectTab = viewModel::selectTab,
        onOpenSearch = onOpenSearch,
        onOpenSettings = onOpenSettings,
        onOpenBook = onOpenBook,
        onAddFolder = { pickFolder.launch(null) },
        onRescan = viewModel::rescan,
    )
}

@Composable
internal fun LibraryScreen(
    state: LibraryUiState,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onAddFolder: () -> Unit,
    onRescan: () -> Unit,
) {
    LargeTitleScaffold(
        title = stringResource(R.string.library_title),
        actions = {
            TopBarAction(ChapterIcons.Search, stringResource(DesignR.string.cd_search), onOpenSearch)
            LibraryOverflowMenu(onAddFolder = onAddFolder, onRescan = onRescan, onOpenSettings = onOpenSettings)
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LibraryTabs(state = state, onSelectTab = onSelectTab, onOpenBook = onOpenBook, onAddFolder = onAddFolder, onRescan = onRescan)
        }
    }
}

@Composable
private fun LibraryTabs(
    state: LibraryUiState,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenBook: (Long) -> Unit,
    onAddFolder: () -> Unit,
    onRescan: () -> Unit,
) {
    val tabs = state.tabs
    val initialPage = tabs.indexOf(state.selectedTab).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialPage) { tabs.size }

    LaunchedEffect(pagerState, tabs) {
        snapshotFlow { pagerState.settledPage }.collect { page -> tabs.getOrNull(page)?.let(onSelectTab) }
    }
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
        when (val tab = tabs[page]) {
            LibraryTab.BOOKS -> BooksPage(state, onOpenBook, onAddFolder, onRescan)
            else -> PlaceholderTabPage(tab)
        }
    }
}

@Composable
private fun BooksPage(state: LibraryUiState, onOpenBook: (Long) -> Unit, onAddFolder: () -> Unit, onRescan: () -> Unit) {
    val books = state.books
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding()) {
        scanStatusItem(state.scan, onRescan)
        when {
            books == null -> Unit
            books.isEmpty() && state.scan !is ScanState.Running -> item(key = "empty") {
                EmptyState(
                    icon = ChapterIcons.AutoStories,
                    title = stringResource(if (state.hasRoots) R.string.library_empty_scanned_title else R.string.library_empty_books_title),
                    body = stringResource(if (state.hasRoots) R.string.library_empty_scanned_body else R.string.library_empty_books_body),
                    actionLabel = stringResource(R.string.library_add_folder),
                    onAction = onAddFolder,
                )
            }
            else -> bookItems(books, onOpenBook)
        }
    }
}

/** Rows grouped in one One UI card: rounded outer corners, inset dividers. */
private fun LazyListScope.bookItems(books: List<BookListItem>, onOpenBook: (Long) -> Unit) {
    itemsIndexed(books, key = { _, item -> item.book.id }, contentType = { _, _ -> "book" }) { index, item ->
        val radius = 26.dp
        val shape = RoundedCornerShape(
            topStart = if (index == 0) radius else 0.dp,
            topEnd = if (index == 0) radius else 0.dp,
            bottomStart = if (index == books.lastIndex) radius else 0.dp,
            bottomEnd = if (index == books.lastIndex) radius else 0.dp,
        )
        Column(Modifier.padding(horizontal = ChapterTheme.spacing.gutter).clip(shape).background(ChapterTheme.colors.card)) {
            BookRow(item = item, onClick = { onOpenBook(item.book.id) })
            if (index < books.lastIndex) {
                HorizontalDivider(Modifier.padding(start = 94.dp, end = 16.dp), color = ChapterTheme.colors.divider)
            }
        }
    }
}

private fun LazyListScope.scanStatusItem(scan: ScanState, onRetry: () -> Unit) {
    when (scan) {
        is ScanState.Running -> item(key = "scan") { ScanBanner(scan) }
        is ScanState.Failed -> item(key = "scan-failed") {
            EmptyState(
                icon = ChapterIcons.Info,
                title = stringResource(R.string.library_scan_failed),
                actionLabel = stringResource(R.string.library_scan_retry),
                onAction = onRetry,
            )
        }
        ScanState.Idle -> Unit
    }
}

@Composable
private fun ScanBanner(scan: ScanState.Running) {
    val colors = ChapterTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ChapterTheme.spacing.gutter, vertical = 8.dp)
            .clip(ChapterTheme.shapes.cardGroup)
            .background(colors.accentContainer)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(20.dp), color = colors.accent, strokeWidth = 2.dp)
        Spacer(Modifier.width(14.dp))
        Text(
            text = pluralStringResource(R.plurals.library_scanning, scan.booksFound, scan.booksFound),
            style = ChapterTheme.typography.label,
            color = colors.onAccentContainer,
        )
    }
}

@Composable
private fun PlaceholderTabPage(tab: LibraryTab) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding()) {
        item(key = "empty") {
            EmptyState(
                icon = tab.icon,
                title = stringResource(R.string.library_empty_tab_title),
                body = stringResource(R.string.library_empty_tab_body, stringResource(tab.labelRes)),
            )
        }
    }
}

@Composable
private fun listPadding(): PaddingValues {
    val bottomInset = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues()
    return PaddingValues(top = 8.dp, bottom = bottomInset.calculateBottomPadding() + ChapterTheme.spacing.miniPlayerHeight + 24.dp)
}

@Composable
private fun LibraryOverflowMenu(onAddFolder: () -> Unit, onRescan: () -> Unit, onOpenSettings: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        TopBarAction(ChapterIcons.MoreVert, stringResource(DesignR.string.cd_more_options)) { expanded = true }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = ChapterTheme.shapes.dialog,
            containerColor = ChapterTheme.colors.sheet,
        ) {
            MenuItem(R.string.library_menu_add_folder) { expanded = false; onAddFolder() }
            MenuItem(R.string.library_menu_rescan) { expanded = false; onRescan() }
            MenuItem(R.string.library_menu_settings) { expanded = false; onOpenSettings() }
        }
    }
}

@Composable
private fun MenuItem(@StringRes label: Int, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(label), style = ChapterTheme.typography.body) }, onClick = onClick)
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

internal fun previewBook(id: Long, title: String, author: String?, total: Long, position: Long, cover: String? = null, missing: Boolean = false) =
    BookListItem(
        Book(
            id = id, title = title, author = author, narrator = null, series = null, seriesIndex = null, genre = null, year = null,
            description = null, rootUri = "content://$id", coverUri = cover, totalDurationMs = total, addedAt = 0, lastPlayedAt = null,
            status = if (position > 0) BookStatus.IN_PROGRESS else BookStatus.NOT_STARTED, playbackSpeed = null,
            isFavorite = false, isMissing = missing,
        ),
        position,
    )

internal val PreviewBooks = listOf(
    previewBook(1, "The Long Voyage", "A. Writer", 36_000_000, 11_520_000),
    previewBook(2, "Harbour Lights", "M. Stone", 22_380_000, 0),
    previewBook(3, "A Quiet Year in the Mountains", "J. Rivera", 41_000_000, 39_000_000),
    previewBook(4, "Field Notes", null, 9_000_000, 0, missing = true),
)

@PreviewLightDark
@Composable
private fun LibraryScreenPreview() {
    ChapterTheme {
        LibraryScreen(LibraryUiState(books = PreviewBooks, scan = ScanState.Running(4, 120), hasRoots = true), {}, {}, {}, {}, {}, {})
    }
}

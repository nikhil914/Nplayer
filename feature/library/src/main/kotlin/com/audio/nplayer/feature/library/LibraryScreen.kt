package com.audio.nplayer.feature.library

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.component.PillTabRow
import com.audio.nplayer.core.designsystem.component.SectionHeader
import com.audio.nplayer.core.designsystem.component.TopBarAction
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.CollectionSummary
import com.audio.nplayer.core.model.GroupKind
import com.audio.nplayer.core.model.LibraryFilter
import com.audio.nplayer.core.model.LibraryPrefs
import com.audio.nplayer.core.model.LibrarySort
import com.audio.nplayer.core.model.LibraryTab
import com.audio.nplayer.core.model.LibraryViewMode
import com.audio.nplayer.core.scanner.ScanState
import com.audio.nplayer.core.designsystem.R as DesignR

/** Navigation out of the Library. */
class LibraryNavigation(
    val onOpenSearch: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onOpenBook: (Long) -> Unit = {},
    val onOpenGroup: (GroupKind, String) -> Unit = { _, _ -> },
    val onOpenCollection: (Long) -> Unit = {},
    val onEditBook: (Long) -> Unit = {},
)

@Composable
internal fun LibraryRoute(navigation: LibraryNavigation, viewModel: LibraryViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val event by viewModel.events.collectAsStateWithLifecycle()
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { viewModel.addFolder(it.toString()) }
    }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(event) {
        val message = when (val e = event) {
            is LibraryEvent.Deleted -> if (e.failed == 0) {
                resources.getQuantityString(R.plurals.library_deleted, e.count, e.count)
            } else {
                resources.getString(R.string.library_delete_failed, e.failed)
            }
            is LibraryEvent.AddedToCollection -> resources.getQuantityString(R.plurals.library_added_to_collection, e.count, e.count, e.name)
            null -> null
        } ?: return@LaunchedEffect
        viewModel.consumeEvent()
        snackbar.showSnackbar(message)
    }
    BackHandler(enabled = state.isSelecting) { viewModel.clearSelection() }

    LibraryScreen(
        state = state,
        navigation = navigation,
        actions = LibraryActionsUi(
            onSelectTab = viewModel::selectTab,
            onFilter = viewModel::setFilter,
            onSort = viewModel::setSort,
            onToggleView = viewModel::toggleViewMode,
            onAddFolder = { pickFolder.launch(null) },
            onRescan = viewModel::rescan,
            onToggleSelect = viewModel::toggleSelection,
            onSelectAll = viewModel::selectAll,
            onClearSelection = viewModel::clearSelection,
            onPlaySelection = viewModel::playSelection,
            onMarkSelection = viewModel::markSelection,
            onHideSelection = viewModel::hideSelection,
            onDeleteSelection = viewModel::deleteSelection,
            onAddSelectionTo = viewModel::addSelectionTo,
            onAddSelectionToNew = viewModel::addSelectionToNew,
            onCreateCollection = viewModel::createCollection,
            onPlayFile = viewModel::playFile,
            onShuffleFiles = viewModel::shuffleFiles,
        ),
        snackbar = snackbar,
    )
}

/** Library UI callbacks. */
internal class LibraryActionsUi(
    val onSelectTab: (LibraryTab) -> Unit = {},
    val onFilter: (LibraryFilter) -> Unit = {},
    val onSort: (LibrarySort) -> Unit = {},
    val onToggleView: () -> Unit = {},
    val onAddFolder: () -> Unit = {},
    val onRescan: () -> Unit = {},
    val onToggleSelect: (Long) -> Unit = {},
    val onSelectAll: () -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onPlaySelection: () -> Unit = {},
    val onMarkSelection: (Boolean) -> Unit = {},
    val onHideSelection: () -> Unit = {},
    val onDeleteSelection: () -> Unit = {},
    val onAddSelectionTo: (CollectionSummary) -> Unit = {},
    val onAddSelectionToNew: (String) -> Unit = {},
    val onCreateCollection: (String) -> Unit = {},
    val onPlayFile: (com.audio.nplayer.core.model.FileListItem) -> Unit = {},
    val onShuffleFiles: () -> Unit = {},
)

@Composable
internal fun LibraryScreen(
    state: LibraryUiState,
    navigation: LibraryNavigation,
    actions: LibraryActionsUi,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var dialog by rememberSaveable { mutableStateOf<LibraryDialog?>(null) }
    val selecting = state.isSelecting
    LargeTitleScaffold(
        title = if (selecting) {
            pluralStringResource(R.plurals.library_selected, state.selection.size, state.selection.size)
        } else {
            stringResource(R.string.library_title)
        },
        onNavigateUp = if (selecting) actions.onClearSelection else null,
        navigationIcon = ChapterIcons.Close,
        navigationLabel = stringResource(R.string.library_selection_cancel),
        actions = {
            if (selecting) {
                TopBarAction(ChapterIcons.Check, stringResource(R.string.library_select_all), actions.onSelectAll)
            } else {
                TopBarAction(ChapterIcons.Search, stringResource(DesignR.string.cd_search), navigation.onOpenSearch)
                LibraryOverflowMenu(onAddFolder = actions.onAddFolder, onRescan = actions.onRescan, onOpenSettings = navigation.onOpenSettings)
            }
        },
        bottomBar = {
            if (selecting) {
                SelectionBar(
                    state = state,
                    onPlay = actions.onPlaySelection,
                    onAddToCollection = { dialog = LibraryDialog.ADD_TO_COLLECTION },
                    onMark = actions.onMarkSelection,
                    onEdit = { state.selection.singleOrNull()?.let { navigation.onEditBook(it); actions.onClearSelection() } },
                    onHide = actions.onHideSelection,
                    onDelete = { dialog = LibraryDialog.DELETE },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LibraryTabs(state, navigation, actions, onNewCollection = { dialog = LibraryDialog.NEW_COLLECTION })
        }
    }

    when (dialog) {
        LibraryDialog.ADD_TO_COLLECTION -> AddToCollectionDialog(
            collections = state.collections,
            onPick = { actions.onAddSelectionTo(it); dialog = null },
            onCreate = { actions.onAddSelectionToNew(it); dialog = null },
            onDismiss = { dialog = null },
        )
        LibraryDialog.DELETE -> DeleteBooksDialog(
            count = state.selection.size,
            onConfirm = { actions.onDeleteSelection(); dialog = null },
            onDismiss = { dialog = null },
        )
        LibraryDialog.NEW_COLLECTION -> NameDialog(
            title = stringResource(R.string.library_new_collection),
            initial = "",
            onConfirm = { actions.onCreateCollection(it); dialog = null },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }
}

internal enum class LibraryDialog { ADD_TO_COLLECTION, DELETE, NEW_COLLECTION }

@Composable
private fun LibraryTabs(state: LibraryUiState, navigation: LibraryNavigation, actions: LibraryActionsUi, onNewCollection: () -> Unit) {
    val tabs = state.tabs
    val pagerState = rememberPagerState(initialPage = tabs.indexOf(state.selectedTab).coerceAtLeast(0)) { tabs.size }
    LaunchedEffect(pagerState, tabs) {
        snapshotFlow { pagerState.settledPage }.collect { page -> tabs.getOrNull(page)?.let(actions.onSelectTab) }
    }
    LaunchedEffect(state.selectedTab) {
        val target = tabs.indexOf(state.selectedTab)
        if (target >= 0 && target != pagerState.currentPage) pagerState.animateScrollToPage(target)
    }
    if (!state.isSelecting) {
        PillTabRow(
            labels = tabs.map { stringResource(it.labelRes) },
            selectedIndex = pagerState.currentPage,
            onSelect = { index -> actions.onSelectTab(tabs[index]) },
        )
    }
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        key = { tabs[it].name },
        userScrollEnabled = !state.isSelecting,
    ) { page ->
        when (val tab = tabs[page]) {
            LibraryTab.BOOKS -> BooksPage(state, navigation, actions)
            LibraryTab.AUTHORS -> GroupPage(state, GroupKind.AUTHOR, tab, navigation)
            LibraryTab.NARRATORS -> GroupPage(state, GroupKind.NARRATOR, tab, navigation)
            LibraryTab.SERIES -> GroupPage(state, GroupKind.SERIES, tab, navigation)
            LibraryTab.GENRES -> GroupPage(state, GroupKind.GENRE, tab, navigation)
            LibraryTab.FOLDERS -> FoldersPage(state, navigation, actions)
            LibraryTab.COLLECTIONS -> CollectionsPage(state, navigation, onNewCollection)
            LibraryTab.FILES -> FilesPage(state, actions)
        }
    }
}

// ---------------- Books ----------------

@Composable
private fun BooksPage(state: LibraryUiState, navigation: LibraryNavigation, actions: LibraryActionsUi) {
    val books = state.books
    BookCollection(
        items = books.orEmpty(),
        viewMode = state.prefs.viewMode,
        selection = state.selection,
        onOpen = navigation.onOpenBook,
        onToggleSelect = actions.onToggleSelect,
    ) {
        scanStatus(state.scan, actions.onRescan)
        if (!state.isSelecting && !state.allBooks.isNullOrEmpty()) {
            fullWidth("filters") { FilterChips(state.prefs.filter, actions.onFilter) }
            fullWidth("sort") { SortRow(state.prefs, actions.onSort, actions.onToggleView) }
            val continueItems = state.continueListening
            if (continueItems.isNotEmpty()) {
                fullWidth("continue") { ContinueListening(continueItems, navigation.onOpenBook) }
            }
        }
        when {
            books == null -> Unit
            state.allBooks.isNullOrEmpty() && state.scan !is ScanState.Running -> fullWidth("empty") {
                EmptyState(
                    icon = ChapterIcons.AutoStories,
                    title = stringResource(if (state.hasRoots) R.string.library_empty_scanned_title else R.string.library_empty_books_title),
                    body = stringResource(if (state.hasRoots) R.string.library_empty_scanned_body else R.string.library_empty_books_body),
                    actionLabel = stringResource(R.string.library_add_folder),
                    onAction = actions.onAddFolder,
                )
            }
            books.isEmpty() -> fullWidth("empty-filter") {
                EmptyState(icon = ChapterIcons.Sort, title = stringResource(R.string.library_empty_filter))
            }
        }
    }
}

@Composable
private fun FilterChips(current: LibraryFilter, onFilter: (LibraryFilter) -> Unit) {
    val colors = ChapterTheme.colors
    LazyRow(
        contentPadding = PaddingValues(horizontal = ChapterTheme.spacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(LibraryFilter.entries) { filter ->
            FilterChip(
                selected = filter == current,
                onClick = { onFilter(filter) },
                label = { Text(stringResource(filter.labelRes), style = ChapterTheme.typography.label) },
                shape = ChapterTheme.shapes.pill,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = colors.card,
                    selectedContainerColor = colors.accentContainer,
                    selectedLabelColor = colors.onAccentContainer,
                ),
                border = null,
            )
        }
    }
}

@Composable
private fun SortRow(prefs: LibraryPrefs, onSort: (LibrarySort) -> Unit, onToggleView: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = ChapterTheme.spacing.gutter, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Surface(
                onClick = { open = true },
                shape = ChapterTheme.shapes.pill,
                color = androidx.compose.ui.graphics.Color.Transparent,
                contentColor = ChapterTheme.colors.onSurface,
            ) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    ChapterIconImage(ChapterIcons.Sort, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(prefs.sort.labelRes), style = ChapterTheme.typography.label)
                }
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = ChapterTheme.shapes.menu, containerColor = ChapterTheme.colors.sheet) {
                LibrarySort.entries.forEach { sort ->
                    DropdownMenuItem(
                        text = { Text(stringResource(sort.labelRes), style = ChapterTheme.typography.body) },
                        trailingIcon = { if (sort == prefs.sort) ChapterIconImage(ChapterIcons.Check, null, tint = ChapterTheme.colors.accentText) },
                        onClick = { open = false; onSort(sort) },
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        val grid = prefs.viewMode == LibraryViewMode.GRID
        TopBarAction(
            if (grid) ChapterIcons.ViewList else ChapterIcons.GridView,
            stringResource(if (grid) R.string.library_view_list else R.string.library_view_grid),
            onToggleView,
        )
    }
}

@Composable
private fun ContinueListening(items: List<BookListItem>, onOpen: (Long) -> Unit) {
    Column {
        SectionHeader(stringResource(R.string.library_continue_listening), Modifier.padding(start = ChapterTheme.spacing.gutter))
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            items(items, key = { it.book.id }) { item ->
                BookGridItem(item, onClick = { onOpen(item.book.id) }, modifier = Modifier.width(132.dp))
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.scanStatus(scan: ScanState, onRetry: () -> Unit) {
    when (scan) {
        is ScanState.Running -> fullWidth("scan") { ScanBanner(scan) }
        is ScanState.Failed -> fullWidth("scan-failed") {
            EmptyState(icon = ChapterIcons.Info, title = stringResource(R.string.library_scan_failed), actionLabel = stringResource(R.string.library_scan_retry), onAction = onRetry)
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
        Text(pluralStringResource(R.plurals.library_scanning, scan.booksFound, scan.booksFound), style = ChapterTheme.typography.label, color = colors.onAccentContainer)
    }
}

@Composable
private fun SelectionBar(
    state: LibraryUiState,
    onPlay: () -> Unit,
    onAddToCollection: () -> Unit,
    onMark: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onHide: () -> Unit,
    onDelete: () -> Unit,
) {
    val finished = state.selectionAllFinished
    Surface(color = ChapterTheme.colors.sheet, contentColor = ChapterTheme.colors.onSurface, shadowElevation = 8.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            SelectionAction(ChapterIcons.Play, R.string.library_action_play, onPlay)
            SelectionAction(ChapterIcons.Collections, R.string.library_action_collection, onAddToCollection)
            SelectionAction(ChapterIcons.Check, if (finished) R.string.library_action_unfinished else R.string.library_action_finished) { onMark(!finished) }
            if (state.selection.size == 1) SelectionAction(ChapterIcons.Edit, R.string.library_action_edit, onEdit)
            SelectionAction(ChapterIcons.Hide, R.string.library_action_hide, onHide)
            SelectionAction(ChapterIcons.Delete, R.string.library_action_delete, onDelete)
        }
    }
}

@Composable
private fun SelectionAction(icon: ChapterIcon, @StringRes label: Int, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(ChapterTheme.shapes.artworkSmall)
            .androidxClickable(onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ChapterIconImage(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        Text(stringResource(label), style = ChapterTheme.typography.caption, maxLines = 1)
    }
}

private fun Modifier.androidxClickable(onClick: () -> Unit) = this.clickable(onClick = onClick)

// ---------------- Groups (authors, narrators, series, genres) ----------------

@Composable
private fun GroupPage(state: LibraryUiState, kind: GroupKind, tab: LibraryTab, navigation: LibraryNavigation) {
    val groups = state.groups(kind)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding()) {
        if (groups.isEmpty()) {
            item("empty") {
                EmptyState(icon = tab.icon, title = stringResource(R.string.library_empty_tab_title), body = stringResource(R.string.library_empty_tab_body, stringResource(tab.labelRes)))
            }
        }
        itemsIndexed(groups, key = { _, g -> g.name }) { index, group ->
            GroupedListCell(index, groups.size, dividerStart = 84.dp) {
                GroupRow(group.name, pluralStringResource(R.plurals.library_book_count, group.bookCount, group.bookCount), group.coverUri, group.coverTitle) {
                    navigation.onOpenGroup(kind, group.name)
                }
            }
        }
    }
}

@Composable
internal fun GroupRow(title: String, subtitle: String, coverUri: String?, coverTitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(ChapterTheme.colors.card).androidxClickable(onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookCover(coverUri, coverTitle, Modifier.size(52.dp), shape = ChapterTheme.shapes.artworkSmall)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = ChapterTheme.typography.listTitle, color = ChapterTheme.colors.onSurface, maxLines = 1)
            Text(subtitle, style = ChapterTheme.typography.listSubtitle, color = ChapterTheme.colors.onSurfaceMuted)
        }
        ChapterIconImage(ChapterIcons.ChevronRight, contentDescription = null, tint = ChapterTheme.colors.onSurfaceMuted)
    }
}

// ---------------- Folders ----------------

@Composable
private fun FoldersPage(state: LibraryUiState, navigation: LibraryNavigation, actions: LibraryActionsUi) {
    val sections = state.folders
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding()) {
        if (sections.isEmpty()) {
            item("empty") {
                EmptyState(
                    icon = ChapterIcons.Folder,
                    title = stringResource(R.string.library_empty_books_title),
                    actionLabel = stringResource(R.string.library_add_folder),
                    onAction = actions.onAddFolder,
                )
            }
        }
        sections.forEach { section ->
            item("root-${section.root.id}") {
                val suffix = if (section.root.accessLost) " · " + stringResource(R.string.library_folder_access_lost) else ""
                SectionHeader(section.root.displayName + suffix, Modifier.padding(start = ChapterTheme.spacing.gutter))
            }
            itemsIndexed(section.books, key = { _, b -> "f-${section.root.id}-${b.book.id}" }) { index, item ->
                GroupedListCell(index, section.books.size) {
                    BookRow(item, onClick = { navigation.onOpenBook(item.book.id) })
                }
            }
        }
    }
}

// ---------------- Collections ----------------

@Composable
private fun CollectionsPage(state: LibraryUiState, navigation: LibraryNavigation, onNew: () -> Unit) {
    val collections = state.collections
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding()) {
        item("new") {
            GroupedListCell(0, 1) {
                ListRow(
                    title = stringResource(R.string.library_new_collection),
                    leadingIcon = ChapterIcons.Add,
                    onClick = onNew,
                )
            }
        }
        if (collections.isNotEmpty()) item("header") { Spacer(Modifier.size(12.dp)) }
        itemsIndexed(collections, key = { _, c -> c.id }) { index, c ->
            GroupedListCell(index, collections.size, dividerStart = 84.dp) {
                GroupRow(c.name, pluralStringResource(R.plurals.library_book_count, c.bookCount, c.bookCount), c.coverUri, c.name) {
                    navigation.onOpenCollection(c.id)
                }
            }
        }
    }
}

// ---------------- Files ----------------

@Composable
private fun FilesPage(state: LibraryUiState, actions: LibraryActionsUi) {
    val files = state.files
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding()) {
        if (files.isEmpty()) {
            item("empty") { EmptyState(icon = ChapterIcons.AudioFile, title = stringResource(R.string.library_empty_tab_title)) }
        } else {
            item("shuffle") {
                GroupedListCell(0, 1) {
                    ListRow(title = stringResource(R.string.library_shuffle), leadingIcon = ChapterIcons.Shuffle, onClick = actions.onShuffleFiles)
                }
                Spacer(Modifier.size(12.dp))
            }
        }
        itemsIndexed(files, key = { _, f -> f.fileId }) { index, file ->
            GroupedListCell(index, files.size, dividerStart = 20.dp) {
                ListRow(
                    title = file.displayName,
                    summary = file.bookTitle,
                    onClick = { actions.onPlayFile(file) },
                ) {
                    Text(formatClock(file.durationMs), style = ChapterTheme.typography.time, color = ChapterTheme.colors.onSurfaceMuted)
                }
            }
        }
    }
}

// ---------------- Menus ----------------

@Composable
private fun LibraryOverflowMenu(onAddFolder: () -> Unit, onRescan: () -> Unit, onOpenSettings: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        TopBarAction(ChapterIcons.MoreVert, stringResource(DesignR.string.cd_more_options)) { expanded = true }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, shape = ChapterTheme.shapes.menu, containerColor = ChapterTheme.colors.sheet) {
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

// ---------------- Labels ----------------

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

internal val LibraryTab.icon: ChapterIcon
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

@get:StringRes
private val LibraryFilter.labelRes: Int
    get() = when (this) {
        LibraryFilter.ALL -> R.string.library_filter_all
        LibraryFilter.IN_PROGRESS -> R.string.library_filter_in_progress
        LibraryFilter.NOT_STARTED -> R.string.library_filter_not_started
        LibraryFilter.FINISHED -> R.string.library_filter_finished
        LibraryFilter.FAVORITES -> R.string.library_filter_favorites
    }

@get:StringRes
private val LibrarySort.labelRes: Int
    get() = when (this) {
        LibrarySort.RECENTLY_PLAYED -> R.string.library_sort_recently_played
        LibrarySort.RECENTLY_ADDED -> R.string.library_sort_recently_added
        LibrarySort.TITLE -> R.string.library_sort_title
        LibrarySort.AUTHOR -> R.string.library_sort_author
        LibrarySort.DURATION -> R.string.library_sort_duration
        LibrarySort.PROGRESS -> R.string.library_sort_progress
    }

// ---------------- Previews ----------------

internal fun previewBook(id: Long, title: String, author: String?, total: Long, position: Long, cover: String? = null, missing: Boolean = false, played: Long? = null) =
    BookListItem(
        Book(
            id = id, title = title, author = author, narrator = null, series = null, seriesIndex = null, genre = null, year = null,
            description = null, rootUri = "content://$id", coverUri = cover, totalDurationMs = total, addedAt = id, lastPlayedAt = played,
            status = if (position > 0) BookStatus.IN_PROGRESS else BookStatus.NOT_STARTED, playbackSpeed = null,
            isFavorite = false, isMissing = missing, libraryRootId = 1,
        ),
        position,
    )

internal val PreviewBooks = listOf(
    previewBook(1, "The Long Voyage", "A. Writer", 36_000_000, 11_520_000, played = 30),
    previewBook(2, "Harbour Lights", "M. Stone", 22_380_000, 0),
    previewBook(3, "A Quiet Year in the Mountains", "J. Rivera", 41_000_000, 39_000_000, played = 20),
    previewBook(4, "Field Notes", null, 9_000_000, 0, missing = true),
)

@PreviewLightDark
@Composable
private fun LibraryScreenPreview() {
    ChapterTheme {
        LibraryScreen(LibraryUiState(allBooks = PreviewBooks, scan = ScanState.Running(4, 120), hasRoots = true), LibraryNavigation(), LibraryActionsUi())
    }
}

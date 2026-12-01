package com.audio.nplayer.feature.library.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.LocalAppChrome
import com.audio.nplayer.core.designsystem.component.OnTabReselected
import com.audio.nplayer.core.designsystem.component.SectionHeader
import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.BookGroup
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.ChapterHit
import com.audio.nplayer.core.model.GroupKind
import com.audio.nplayer.feature.library.BookRow
import com.audio.nplayer.feature.library.GroupRow
import com.audio.nplayer.feature.library.GroupedListCell
import com.audio.nplayer.feature.library.R
import com.audio.nplayer.feature.library.navigation.SearchNavigation
import com.audio.nplayer.feature.library.playDiscState
import kotlinx.coroutines.launch

/** Search's tab key for tab taps and re-taps (matches the shell's tab name). */
const val SEARCH_TAB = "SEARCH"

@Composable
internal fun SearchRoute(navigation: SearchNavigation, viewModel: SearchViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SearchScreen(
        state = state,
        callbacks = SearchCallbacks(
            onQueryChange = viewModel::setQuery,
            onSubmit = viewModel::commitQuery,
            onOpenBook = { viewModel.commitQuery(); navigation.onOpenBook(it) },
            onOpenGroup = { kind, name -> viewModel.commitQuery(); navigation.onOpenGroup(kind, name) },
            onPlayChapter = viewModel::playChapter,
            onPlayBook = viewModel::playOrPause,
            onClearRecent = viewModel::clearRecent,
            onRestoreRecent = viewModel::restoreRecent,
            onBrowse = navigation.onBrowse,
            onBrowseFolders = navigation.onBrowseFolders,
            onOpenBookmarks = navigation.onOpenBookmarks,
        ),
    )
}

internal class SearchCallbacks(
    val onQueryChange: (String) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onOpenBook: (Long) -> Unit = {},
    val onOpenGroup: (GroupKind, String) -> Unit = { _, _ -> },
    val onPlayChapter: (ChapterHit) -> Unit = {},
    val onPlayBook: (BookListItem) -> Unit = {},
    val onClearRecent: () -> Unit = {},
    val onRestoreRecent: (List<String>) -> Unit = {},
    val onBrowse: (GroupKind) -> Unit = {},
    val onBrowseFolders: () -> Unit = {},
    val onOpenBookmarks: () -> Unit = {},
)

/**
 * Search & Browse tab (redesign N7): the field is docked at the bottom, in thumb reach, and rides
 * on the keyboard while typing. At rest the screen shows Browse tiles and recent searches.
 */
@Composable
internal fun SearchScreen(state: SearchUiState, callbacks: SearchCallbacks) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val chrome = LocalAppChrome.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val density = LocalDensity.current
    var fieldHeight by remember { mutableStateOf(72.dp) }
    // Tapping the Search tab opens the keyboard (1 tap to typing); arriving by back does not.
    LaunchedEffect(Unit) {
        if (chrome.consumeTabTap(SEARCH_TAB)) focusRequester.requestFocus()
    }
    OnTabReselected(SEARCH_TAB) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    val clearRecent: () -> Unit = {
        val cleared = state.recent
        callbacks.onClearRecent()
        scope.launch {
            val result = snackbar.showSnackbar(
                message = resources.getString(R.string.search_cleared),
                actionLabel = resources.getString(R.string.search_undo),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) callbacks.onRestoreRecent(cleared)
        }
    }

    // At rest the field floats above the bar and mini player; while typing it sits right on top
    // of the keyboard. Read in the layout phase, so the keyboard animation doesn't recompose.
    val restBottom = bottomContentPadding(extra = 0.dp) + 8.dp
    val ime = WindowInsets.ime
    LargeTitleScaffold(
        title = stringResource(R.string.search_title),
        tabRoot = true,
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = fieldHeight)) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .aboveKeyboardOr(ime, restBottom),
        ) {
            val listPadding = PaddingValues(bottom = 8.dp)
            val results = state.results
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    results == null -> RestContent(state.recent, callbacks, clearRecent, listPadding)
                    results.isEmpty -> Box(Modifier.fillMaxSize().padding(top = 24.dp), contentAlignment = Alignment.TopCenter) {
                        EmptyState(icon = ChapterIcons.Search, title = stringResource(R.string.search_no_results, state.query))
                    }
                    else -> LazyColumn(Modifier.fillMaxSize().testTag(SEARCH_RESULTS_TAG), contentPadding = listPadding) {
                        searchResults(results, state, callbacks)
                    }
                }
            }
            DockedSearchField(
                query = state.query,
                callbacks = callbacks,
                focusRequester = focusRequester,
                onSearch = { callbacks.onSubmit(); keyboard?.hide() },
                modifier = Modifier.onSizeChanged { fieldHeight = with(density) { it.height.toDp() } },
            )
        }
    }
}

/**
 * Bottom space of the larger of [rest] (bar + mini player) and the keyboard, measured each frame
 * in the layout phase so the field tracks the keyboard with no gap and no recomposition.
 */
private fun Modifier.aboveKeyboardOr(ime: WindowInsets, rest: Dp): Modifier = layout { measurable, constraints ->
    val bottom = maxOf(rest.roundToPx(), ime.getBottom(this))
    val inner = constraints.offset(vertical = -bottom)
    val placeable = measurable.measure(inner)
    layout(placeable.width, (placeable.height + bottom).coerceIn(constraints.minHeight, constraints.maxHeight)) {
        placeable.place(0, 0)
    }
}

@Composable
private fun DockedSearchField(
    query: String,
    callbacks: SearchCallbacks,
    focusRequester: FocusRequester,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChapterTheme.colors
    TextField(
        value = query,
        onValueChange = callbacks.onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ChapterTheme.spacing.gutter)
            .heightIn(min = 56.dp)
            .focusRequester(focusRequester)
            .testTag(SEARCH_FIELD_TAG),
        placeholder = { Text(stringResource(R.string.search_hint), color = colors.onSurfaceMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        shape = ChapterTheme.shapes.pill,
        textStyle = ChapterTheme.typography.body,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        leadingIcon = { ChapterIconImage(ChapterIcons.Search, contentDescription = null, tint = colors.onSurfaceMuted) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { callbacks.onQueryChange("") }) {
                    ChapterIconImage(ChapterIcons.Close, contentDescription = stringResource(R.string.search_clear))
                }
            }
        },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.sheet,
            unfocusedContainerColor = colors.sheet,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = colors.accent,
        ),
    )
}

// ---------------- At rest: Browse + recent searches ----------------

private data class BrowseTile(val label: Int, val icon: ChapterIcon, val onClick: (SearchCallbacks) -> Unit)

private val BrowseTiles = listOf(
    BrowseTile(R.string.library_tab_series, ChapterIcons.Stacks) { it.onBrowse(GroupKind.SERIES) },
    BrowseTile(R.string.library_tab_authors, ChapterIcons.Person) { it.onBrowse(GroupKind.AUTHOR) },
    BrowseTile(R.string.library_tab_narrators, ChapterIcons.Mic) { it.onBrowse(GroupKind.NARRATOR) },
    BrowseTile(R.string.library_tab_genres, ChapterIcons.Category) { it.onBrowse(GroupKind.GENRE) },
    BrowseTile(R.string.library_tab_folders, ChapterIcons.Folder) { it.onBrowseFolders() },
    BrowseTile(R.string.search_browse_bookmarks, ChapterIcons.Bookmarks) { it.onOpenBookmarks() },
)

@Composable
private fun RestContent(recent: List<String>, callbacks: SearchCallbacks, onClear: () -> Unit, contentPadding: PaddingValues) {
    LazyColumn(Modifier.fillMaxSize().testTag(SEARCH_REST_TAG), contentPadding = contentPadding) {
        item("browse_header") { SectionHeader(stringResource(R.string.search_browse), Modifier.padding(start = ChapterTheme.spacing.gutter)) }
        BrowseTiles.chunked(2).forEachIndexed { row, tiles ->
            item("browse_$row") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = ChapterTheme.spacing.gutter, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tiles.forEach { tile -> BrowseTileCard(tile, callbacks, Modifier.weight(1f)) }
                }
            }
        }
        if (recent.isNotEmpty()) {
            item("recent_header") {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionHeader(stringResource(R.string.search_recent), Modifier.weight(1f).padding(start = ChapterTheme.spacing.gutter))
                    TextButton(onClick = onClear) { Text(stringResource(R.string.search_clear_recent), color = ChapterTheme.colors.accentText) }
                }
            }
            val shown = recent.take(MAX_RECENT)
            itemsIndexed(shown, key = { _, q -> "recent_$q" }) { index, q ->
                GroupedListCell(index, shown.size, dividerStart = 56.dp) {
                    Row(
                        Modifier.fillMaxWidth().clickable { callbacks.onQueryChange(q); callbacks.onSubmit() }.padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ChapterIconImage(ChapterIcons.History, contentDescription = null, tint = ChapterTheme.colors.onSurfaceMuted)
                        Spacer(Modifier.width(16.dp))
                        Text(q, style = ChapterTheme.typography.listTitle, color = ChapterTheme.colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        IconButton(onClick = { callbacks.onQueryChange(q) }) {
                            ChapterIconImage(ChapterIcons.Edit, contentDescription = stringResource(R.string.search_fill), tint = ChapterTheme.colors.onSurfaceMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseTileCard(tile: BrowseTile, callbacks: SearchCallbacks, modifier: Modifier) {
    val colors = ChapterTheme.colors
    Row(
        modifier
            .heightIn(min = 72.dp)
            .clip(TileShape)
            .background(colors.card)
            .clickable { tile.onClick(callbacks) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChapterIconImage(tile.icon, contentDescription = null, tint = colors.accentText, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Text(stringResource(tile.label), style = ChapterTheme.typography.listTitle, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------- Results ----------------

private fun LazyListScope.searchResults(results: SearchResults, state: SearchUiState, callbacks: SearchCallbacks) {
    if (results.books.isNotEmpty()) {
        item("h_books") { ResultHeader(R.string.library_tab_books) }
        expandableGroup("books", results.books, key = { "b_${it.book.id}" }) { index, count, item ->
            GroupedListCell(index, count) {
                BookRow(
                    item = item,
                    onClick = { callbacks.onOpenBook(item.book.id) },
                    playState = item.playDiscState(state.loadedBookId, state.loadedIsPlaying),
                    onPlay = { callbacks.onPlayBook(item) },
                )
            }
        }
    }
    GroupKind.entries.forEach { kind ->
        val groups = results.groups.filter { it.kind == kind }
        if (groups.isEmpty()) return@forEach
        item("h_$kind") { ResultHeader(kind.headerRes()) }
        expandableGroup("g_$kind", groups, key = { "g_${kind}_${it.name}" }) { index, count, g -> GroupResult(index, count, g, callbacks) }
    }
    if (results.chapters.isNotEmpty()) {
        item("h_chapters") { ResultHeader(R.string.search_chapters) }
        expandableGroup("chapters", results.chapters, key = { "c_${it.bookId}_${it.globalStartMs}_${it.chapterTitle}" }) { index, count, hit ->
            GroupedListCell(index, count, dividerStart = 16.dp) { ChapterResult(hit) { callbacks.onPlayChapter(hit) } }
        }
    }
}

/** First [PREVIEW_ROWS] rows of a result group, then "Show all N" (spec A5.4). */
private fun <T> LazyListScope.expandableGroup(
    id: String,
    rows: List<T>,
    key: (T) -> Any,
    row: @Composable (index: Int, count: Int, item: T) -> Unit,
) {
    item("expand_$id") {
        var expanded by rememberSaveable(id) { mutableStateOf(false) }
        val shown = if (expanded || rows.size <= PREVIEW_ROWS + 1) rows else rows.take(PREVIEW_ROWS)
        Column {
            shown.forEachIndexed { index, item -> androidx.compose.runtime.key(key(item)) { row(index, shown.size, item) } }
            if (shown.size < rows.size) {
                TextButton(onClick = { expanded = true }, modifier = Modifier.padding(start = ChapterTheme.spacing.gutter)) {
                    Text(stringResource(R.string.search_show_all, rows.size), color = ChapterTheme.colors.accentText)
                }
            }
        }
    }
}

@Composable
private fun ResultHeader(res: Int) {
    SectionHeader(stringResource(res), Modifier.padding(start = ChapterTheme.spacing.gutter))
}

@Composable
private fun GroupResult(index: Int, count: Int, group: BookGroup, callbacks: SearchCallbacks) {
    GroupedListCell(index, count) {
        GroupRow(
            title = group.name,
            subtitle = pluralStringResource(R.plurals.library_book_count, group.bookCount, group.bookCount),
            coverUri = group.coverUri,
            coverTitle = group.coverTitle,
        ) { callbacks.onOpenGroup(group.kind, group.name) }
    }
}

@Composable
private fun ChapterResult(hit: ChapterHit, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        ChapterIconImage(ChapterIcons.Play, contentDescription = null, tint = ChapterTheme.colors.accentText)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(hit.chapterTitle, style = ChapterTheme.typography.listTitle, color = ChapterTheme.colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                hit.bookTitle + " · " + formatClock(hit.globalStartMs),
                style = ChapterTheme.typography.listSubtitle,
                color = ChapterTheme.colors.onSurfaceMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun GroupKind.headerRes(): Int = when (this) {
    GroupKind.AUTHOR -> R.string.library_tab_authors
    GroupKind.NARRATOR -> R.string.library_tab_narrators
    GroupKind.SERIES -> R.string.library_tab_series
    GroupKind.GENRE -> R.string.library_tab_genres
}

private val TileShape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
private const val PREVIEW_ROWS = 3
private const val MAX_RECENT = 8
internal const val SEARCH_FIELD_TAG = "search_field"
internal const val SEARCH_RESULTS_TAG = "search_results"
internal const val SEARCH_REST_TAG = "search_rest"

@PreviewLightDark
@Composable
private fun SearchPreview() {
    ChapterTheme { SearchScreen(SearchUiState(recent = listOf("dune", "le guin")), SearchCallbacks()) }
}

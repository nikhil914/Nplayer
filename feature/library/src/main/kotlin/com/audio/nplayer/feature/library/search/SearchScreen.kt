package com.audio.nplayer.feature.library.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.SectionHeader
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.BookGroup
import com.audio.nplayer.core.model.ChapterHit
import com.audio.nplayer.core.model.GroupKind
import com.audio.nplayer.feature.library.BookRow
import com.audio.nplayer.feature.library.GroupRow
import com.audio.nplayer.feature.library.GroupedListCell
import com.audio.nplayer.feature.library.R
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.feature.library.listPadding
import com.audio.nplayer.core.designsystem.R as DesignR

@Composable
internal fun SearchRoute(
    onBack: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onOpenGroup: (GroupKind, String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SearchScreen(
        state = state,
        callbacks = SearchCallbacks(
            onQueryChange = viewModel::setQuery,
            onSubmit = viewModel::commitQuery,
            onBack = onBack,
            onOpenBook = { viewModel.commitQuery(); onOpenBook(it) },
            onOpenGroup = { kind, name -> viewModel.commitQuery(); onOpenGroup(kind, name) },
            onPlayChapter = viewModel::playChapter,
            onClearRecent = viewModel::clearRecent,
        ),
    )
}

internal class SearchCallbacks(
    val onQueryChange: (String) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onOpenBook: (Long) -> Unit = {},
    val onOpenGroup: (GroupKind, String) -> Unit = { _, _ -> },
    val onPlayChapter: (ChapterHit) -> Unit = {},
    val onClearRecent: () -> Unit = {},
)

@Composable
internal fun SearchScreen(state: SearchUiState, callbacks: SearchCallbacks) {
    Column(Modifier.fillMaxSize().background(ChapterTheme.colors.background).statusBarsPadding().imePadding()) {
        SearchField(state.query, callbacks)
        val results = state.results
        when {
            results == null -> RecentSearches(state.recent, callbacks)
            results.isEmpty -> EmptyState(
                icon = ChapterIcons.Search,
                title = stringResource(R.string.search_no_results, state.query),
                modifier = Modifier.fillMaxWidth(),
            )
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding()) { searchResults(results, callbacks) }
        }
    }
}

@Composable
private fun SearchField(query: String, callbacks: SearchCallbacks) {
    val colors = ChapterTheme.colors
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
        IconButton(onClick = callbacks.onBack) {
            ChapterIconImage(ChapterIcons.ArrowBack, contentDescription = stringResource(DesignR.string.cd_back))
        }
        TextField(
            value = query,
            onValueChange = callbacks.onQueryChange,
            modifier = Modifier.weight(1f).padding(end = 12.dp).focusRequester(focusRequester),
            placeholder = { Text(stringResource(R.string.search_hint), color = colors.onSurfaceMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            shape = ChapterTheme.shapes.pill,
            textStyle = ChapterTheme.typography.body,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { callbacks.onSubmit(); keyboard?.hide() }),
            leadingIcon = { ChapterIconImage(ChapterIcons.Search, contentDescription = null, tint = colors.onSurfaceMuted) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { callbacks.onQueryChange("") }) {
                        ChapterIconImage(ChapterIcons.Close, contentDescription = stringResource(R.string.search_clear))
                    }
                }
            },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colors.card,
                unfocusedContainerColor = colors.card,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = colors.accent,
            ),
        )
    }
}

@Composable
private fun RecentSearches(recent: List<String>, callbacks: SearchCallbacks) {
    if (recent.isEmpty()) {
        EmptyState(icon = ChapterIcons.Search, title = stringResource(R.string.search_empty), modifier = Modifier.fillMaxWidth())
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding()) {
        item("recent_header") {
            Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionHeader(stringResource(R.string.search_recent), Modifier.weight(1f).padding(start = ChapterTheme.spacing.gutter))
                TextButton(onClick = callbacks.onClearRecent) { Text(stringResource(R.string.search_clear_recent), color = ChapterTheme.colors.accentText) }
            }
        }
        itemsIndexed(recent, key = { _, q -> "recent_$q" }) { index, q ->
            GroupedListCell(index, recent.size, dividerStart = 56.dp) {
                Row(
                    Modifier.fillMaxWidth().clickable { callbacks.onQueryChange(q) }.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChapterIconImage(ChapterIcons.History, contentDescription = null, tint = ChapterTheme.colors.onSurfaceMuted)
                    Spacer(Modifier.width(16.dp))
                    Text(q, style = ChapterTheme.typography.listTitle, color = ChapterTheme.colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun LazyListScope.searchResults(results: SearchResults, callbacks: SearchCallbacks) {
    if (results.books.isNotEmpty()) {
        item("h_books") { ResultHeader(R.string.library_tab_books) }
        itemsIndexed(results.books, key = { _, b -> "b_${b.book.id}" }) { index, item ->
            GroupedListCell(index, results.books.size) { BookRow(item = item, onClick = { callbacks.onOpenBook(item.book.id) }) }
        }
    }
    GroupKind.entries.forEach { kind ->
        val groups = results.groups.filter { it.kind == kind }
        if (groups.isEmpty()) return@forEach
        item("h_$kind") { ResultHeader(kind.headerRes()) }
        itemsIndexed(groups, key = { _, g -> "g_${kind}_${g.name}" }) { index, g -> GroupResult(index, groups.size, g, callbacks) }
    }
    if (results.chapters.isNotEmpty()) {
        item("h_chapters") { ResultHeader(R.string.search_chapters) }
        itemsIndexed(results.chapters, key = { i, c -> "c_${c.bookId}_${c.globalStartMs}_$i" }) { index, hit ->
            GroupedListCell(index, results.chapters.size, dividerStart = 16.dp) { ChapterResult(hit) { callbacks.onPlayChapter(hit) } }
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

@PreviewLightDark
@Composable
private fun SearchPreview() {
    ChapterTheme { SearchScreen(SearchUiState(recent = listOf("dune", "le guin")), SearchCallbacks()) }
}

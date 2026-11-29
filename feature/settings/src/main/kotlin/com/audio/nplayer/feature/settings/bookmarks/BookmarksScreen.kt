package com.audio.nplayer.feature.settings.bookmarks

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.feature.settings.R
import kotlinx.coroutines.launch

const val BOOKMARKS_LIST_TAG = "bookmarks_list"

@Composable
internal fun BookmarksRoute(onBack: () -> Unit, onOpenBook: (Long) -> Unit, viewModel: BookmarksViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val context = LocalContext.current
    val exportTitle = stringResource(R.string.bookmarks_export)
    BookmarksScreen(
        state = state,
        snackbar = snackbar,
        onBack = onBack,
        onQuery = viewModel::setQuery,
        onFilter = viewModel::setFilter,
        onPlay = viewModel::play,
        onOpenBook = onOpenBook,
        onExport = {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, exportTitle)
                .putExtra(Intent.EXTRA_TEXT, exportText(state.groups))
            context.startActivity(Intent.createChooser(send, exportTitle))
        },
        onDelete = { bookmark ->
            viewModel.delete(bookmark.id)
            scope.launch {
                val result = snackbar.showSnackbar(
                    message = resources.getString(R.string.bookmarks_deleted),
                    actionLabel = resources.getString(R.string.bookmarks_undo),
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete(bookmark.id) else viewModel.commitDelete(bookmark.id)
            }
        },
    )
}

@Composable
internal fun BookmarksScreen(
    state: BookmarksUiState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onQuery: (String) -> Unit,
    onFilter: (BookmarkFilter) -> Unit,
    onPlay: (Bookmark) -> Unit,
    onOpenBook: (Long) -> Unit,
    onExport: () -> Unit,
    onDelete: (Bookmark) -> Unit,
) {
    val colors = ChapterTheme.colors
    LargeTitleScaffold(
        title = stringResource(R.string.you_bookmarks),
        onNavigateUp = onBack,
        snackbarHost = { SnackbarHost(snackbar) },
        actions = {
            if (state.total > 0) {
                IconButton(onClick = onExport) {
                    ChapterIconImage(ChapterIcons.Share, contentDescription = stringResource(R.string.bookmarks_export))
                }
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().testTag(BOOKMARKS_LIST_TAG),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottomContentPadding()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!state.loaded) return@LazyColumn
            if (state.total == 0) {
                item("empty") {
                    EmptyState(
                        icon = ChapterIcons.Bookmarks,
                        title = stringResource(R.string.bookmarks_empty_title),
                        body = stringResource(R.string.bookmarks_empty_body),
                    )
                }
                return@LazyColumn
            }
            item("search") {
                TextField(
                    value = state.query,
                    onValueChange = onQuery,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = ChapterTheme.spacing.gutter).heightIn(min = 56.dp),
                    placeholder = { Text(stringResource(R.string.bookmarks_search), color = colors.onSurfaceMuted) },
                    singleLine = true,
                    shape = ChapterTheme.shapes.pill,
                    textStyle = ChapterTheme.typography.body,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    leadingIcon = { ChapterIconImage(ChapterIcons.Search, contentDescription = null, tint = colors.onSurfaceMuted) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { onQuery("") }) {
                                ChapterIconImage(ChapterIcons.Close, contentDescription = stringResource(R.string.bookmarks_clear_search))
                            }
                        }
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = colors.card,
                        unfocusedContainerColor = colors.card,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                )
            }
            item("filters") {
                val filters = BookmarkFilter.entries.filter { it != BookmarkFilter.THIS_BOOK || state.loadedTitle != null }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = ChapterTheme.spacing.gutter),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filters) { filter ->
                        FilterChip(
                            selected = filter == state.filter,
                            onClick = { onFilter(filter) },
                            label = { Text(stringResource(filter.labelRes), style = ChapterTheme.typography.label) },
                            shape = ChapterTheme.shapes.pill,
                            modifier = Modifier.height(40.dp),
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
            if (state.groups.isEmpty()) {
                item("no-match") { EmptyState(icon = ChapterIcons.Search, title = stringResource(R.string.bookmarks_no_match)) }
            }
            state.groups.forEach { group ->
                item("book-${group.bookId}") {
                    CardGroup(header = group.title) {
                        group.bookmarks.forEach { b ->
                            row {
                                ListRow(
                                    title = b.title?.takeIf { it.isNotBlank() } ?: formatClock(b.globalPositionMs),
                                    summary = listOfNotNull(
                                        formatClock(b.globalPositionMs).takeIf { !b.title.isNullOrBlank() },
                                        b.note?.takeIf { it.isNotBlank() },
                                    ).joinToString(" · ").ifEmpty { null },
                                    leadingIcon = ChapterIcons.BookmarkFilled,
                                    onClick = { onPlay(b) },
                                ) {
                                    IconButton(onClick = { onDelete(b) }) {
                                        ChapterIconImage(ChapterIcons.Delete, contentDescription = stringResource(R.string.bookmarks_delete))
                                    }
                                }
                            }
                        }
                        row {
                            ListRow(
                                stringResource(R.string.bookmarks_open_book),
                                onClick = { onOpenBook(group.bookId) },
                                leadingIcon = ChapterIcons.MenuBook,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val BookmarkFilter.labelRes: Int
    get() = when (this) {
        BookmarkFilter.ALL -> R.string.bookmarks_filter_all
        BookmarkFilter.WITH_NOTES -> R.string.bookmarks_filter_notes
        BookmarkFilter.THIS_BOOK -> R.string.bookmarks_filter_this_book
    }

/** Plain-text export: one block per book, one line per bookmark with its note. */
internal fun exportText(groups: List<BookmarkGroup>): String = buildString {
    groups.forEachIndexed { i, g ->
        if (i > 0) append('\n')
        append(g.title)
        g.author?.let { append(" — ").append(it) }
        append('\n')
        g.bookmarks.sortedBy { it.globalPositionMs }.forEach { b ->
            append("• ").append(formatClock(b.globalPositionMs))
            b.title?.takeIf { it.isNotBlank() }?.let { append("  ").append(it) }
            append('\n')
            b.note?.takeIf { it.isNotBlank() }?.let { append("    ").append(it.replace("\n", "\n    ")).append('\n') }
        }
    }
}

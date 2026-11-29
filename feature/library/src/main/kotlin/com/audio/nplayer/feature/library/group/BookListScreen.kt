package com.audio.nplayer.feature.library.group

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.TopBarAction
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.feature.library.BookRow
import com.audio.nplayer.feature.library.GroupedListCell
import com.audio.nplayer.feature.library.NameDialog
import com.audio.nplayer.feature.library.R
import com.audio.nplayer.feature.library.listPadding
import com.audio.nplayer.core.designsystem.R as DesignR

@Composable
internal fun BookListRoute(onBack: () -> Unit, onOpenBook: (Long) -> Unit, viewModel: BookListViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.gone) { if (state.gone) onBack() }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    LargeTitleScaffold(
        title = if (state.isFavourites) stringResource(R.string.library_favourites_shelf) else state.title,
        onNavigateUp = onBack,
        actions = {
            if (state.isCollection) {
                Box {
                    TopBarAction(ChapterIcons.MoreVert, stringResource(DesignR.string.cd_more_options)) { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = ChapterTheme.shapes.menu, containerColor = ChapterTheme.colors.sheet) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.library_rename_collection)) }, onClick = { menu = false; renaming = true })
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.library_delete_collection), color = ChapterTheme.colors.error) },
                            onClick = { menu = false; viewModel.deleteCollection() },
                        )
                    }
                }
            }
        },
    ) { padding ->
        val books = state.books.orEmpty()
        LazyColumn(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()), contentPadding = listPadding()) {
            if (state.books != null && books.isEmpty()) {
                item("empty") { EmptyState(icon = ChapterIcons.AutoStories, title = stringResource(R.string.library_empty_tab_title)) }
            }
            itemsIndexed(books, key = { _, b -> b.book.id }) { index, item ->
                GroupedListCell(index, books.size) {
                    BookRow(
                        item = item,
                        onClick = { onOpenBook(item.book.id) },
                        // In a collection, long-press removes the book from it.
                        onLongClick = { if (state.isCollection) viewModel.removeFromCollection(item.book.id) },
                    )
                }
            }
        }
    }
    if (renaming) {
        NameDialog(
            title = stringResource(R.string.library_rename_collection),
            initial = state.title,
            onConfirm = { viewModel.rename(it); renaming = false },
            onDismiss = { renaming = false },
        )
    }
}

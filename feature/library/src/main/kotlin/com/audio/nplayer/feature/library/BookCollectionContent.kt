package com.audio.nplayer.feature.library

import com.audio.nplayer.core.designsystem.theme.ChapterRadius
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.PlayDiscState
import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.LibraryViewMode

/** Minimum grid cell width: 3 columns on a typical phone, more on tablets. */
private val GridCellMin = 108.dp

/**
 * Books in list or grid mode inside one lazy grid, so headers (filters, continue listening)
 * scroll with the content and the large title collapses either way.
 */
@Composable
internal fun BookCollection(
    items: List<BookListItem>,
    viewMode: LibraryViewMode,
    selection: Set<Long>,
    onOpen: (Long) -> Unit,
    onToggleSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
    /** One-tap play on rows and in-progress grid cells (N6); null hides the button. */
    onPlay: ((BookListItem) -> Unit)? = null,
    loadedBookId: Long? = null,
    loadedIsPlaying: Boolean = false,
    gridState: LazyGridState = rememberLazyGridState(),
    header: LazyGridScope.() -> Unit = {},
) {
    val grid = viewMode == LibraryViewMode.GRID
    val selecting = selection.isNotEmpty()
    LazyVerticalGrid(
        columns = if (grid) GridCells.Adaptive(GridCellMin) else GridCells.Fixed(1),
        state = gridState,
        modifier = modifier.fillMaxSize().testTag(BOOK_COLLECTION_TAG),
        contentPadding = listPadding(),
    ) {
        header()
        itemsIndexed(items, key = { _, item -> item.book.id }, contentType = { _, _ -> if (grid) "grid" else "row" }) { index, item ->
            val id = item.book.id
            val selected = if (selecting) id in selection else null
            val onClick = { if (selecting) onToggleSelect(id) else onOpen(id) }
            val play = if (onPlay != null && !selecting) item.playDiscState(loadedBookId, loadedIsPlaying) else null
            val onPlayItem = { onPlay?.invoke(item); Unit }
            if (grid) {
                BookGridItem(item, onClick, Modifier.padding(horizontal = 4.dp), selected, onLongClick = { onToggleSelect(id) }, playState = play, onPlay = onPlayItem)
            } else {
                GroupedListCell(index, items.size) {
                    BookRow(item, onClick, selected = selected, onLongClick = { onToggleSelect(id) }, playState = play, onPlay = onPlayItem)
                }
            }
        }
    }
}

/** Full-width header cell in a [BookCollection] / grid. */
internal fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = key) { content() }
}

/** One row of a One UI card group spread over lazy cells (rounded outer corners, inset dividers). */
@Composable
internal fun GroupedListCell(index: Int, count: Int, dividerStart: androidx.compose.ui.unit.Dp = 94.dp, content: @Composable () -> Unit) {
    val r = ChapterRadius.xl
    val shape = RoundedCornerShape(
        topStart = if (index == 0) r else 0.dp, topEnd = if (index == 0) r else 0.dp,
        bottomStart = if (index == count - 1) r else 0.dp, bottomEnd = if (index == count - 1) r else 0.dp,
    )
    Column(Modifier.padding(horizontal = ChapterTheme.spacing.gutter).clip(shape).background(ChapterTheme.colors.card)) {
        content()
        if (index < count - 1) HorizontalDivider(Modifier.padding(start = dividerStart, end = 16.dp), color = ChapterTheme.colors.divider)
    }
}

/** List padding that clears the bottom bar and the mini player. */
@Composable
internal fun listPadding(): PaddingValues = PaddingValues(top = 8.dp, bottom = bottomContentPadding())

/** What the row's play button shows; null hides it (missing books). */
internal fun BookListItem.playDiscState(loadedBookId: Long?, loadedIsPlaying: Boolean): PlayDiscState? = when {
    book.isMissing -> null
    book.id == loadedBookId && loadedIsPlaying -> PlayDiscState.PAUSE
    book.status == com.audio.nplayer.core.model.BookStatus.FINISHED && book.id != loadedBookId -> PlayDiscState.REPLAY
    else -> PlayDiscState.PLAY
}

/** Test tag of the scrolling book list/grid. */
internal const val BOOK_COLLECTION_TAG = "library_book_collection"

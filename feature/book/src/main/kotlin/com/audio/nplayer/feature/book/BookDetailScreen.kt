package com.audio.nplayer.feature.book

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.component.ChapterListRow
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.PillButton
import com.audio.nplayer.core.designsystem.component.SectionHeader
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.component.formatDuration
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter

@Composable
internal fun BookDetailRoute(onBack: () -> Unit, viewModel: BookDetailViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BookDetailScreen(
        state = state,
        onBack = onBack,
        onPlay = viewModel::onPlayClicked,
        onChapter = viewModel::playChapter,
        onBookmark = viewModel::playBookmark,
    )
}

/** Cover, metadata, Play/Resume, chapter list and bookmarks. Editing arrives in M6. */
@Composable
internal fun BookDetailScreen(
    state: BookDetailUiState,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onChapter: (Chapter) -> Unit,
    onBookmark: (Bookmark) -> Unit,
) {
    val title = (state as? BookDetailUiState.Ready)?.book?.title ?: stringResource(R.string.book_title_placeholder)
    val bottom = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
    LargeTitleScaffold(title = title, onNavigateUp = onBack) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottom + ChapterTheme.spacing.miniPlayerHeight + 32.dp),
        ) {
            when (state) {
                BookDetailUiState.Loading -> Unit
                BookDetailUiState.NotFound -> item { EmptyState(ChapterIcons.MenuBook, stringResource(R.string.book_not_found)) }
                is BookDetailUiState.Ready -> {
                    item(key = "header") { BookHeader(state, onPlay) }
                    if (state.chapters.isNotEmpty()) {
                        item(key = "chapters-header") { SectionHeader(stringResource(R.string.book_section_chapters), Modifier.padding(start = 16.dp)) }
                        chapterItems(state.chapters, state.currentChapterIndex, onChapter)
                    }
                    if (state.bookmarks.isNotEmpty()) {
                        item(key = "bookmarks-header") { SectionHeader(stringResource(R.string.book_section_bookmarks), Modifier.padding(start = 16.dp)) }
                        bookmarkItems(state.bookmarks, onBookmark)
                    }
                }
            }
        }
    }
}

@Composable
private fun BookHeader(state: BookDetailUiState.Ready, onPlay: () -> Unit) {
    val book = state.book
    val colors = ChapterTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BookCover(book.coverUri, book.title, Modifier.fillMaxWidth(0.62f).aspectRatio(1f))
        Spacer(Modifier.height(10.dp))
        book.author?.let { Text(it, style = ChapterTheme.typography.listTitle, color = colors.onSurface, textAlign = TextAlign.Center) }
        book.narrator?.let { Text(it, style = ChapterTheme.typography.listSubtitle, color = colors.onSurfaceMuted, textAlign = TextAlign.Center) }
        val durationText = formatDuration(book.totalDurationMs)
        if (state.isCurrent && book.totalDurationMs > 0) {
            LinearProgressIndicator(
                progress = { (state.positionMs.toFloat() / book.totalDurationMs).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(0.6f).height(3.dp).padding(top = 4.dp),
                color = colors.accent, trackColor = colors.progressTrack, drawStopIndicator = {}, gapSize = 0.dp,
            )
            Text(stringResource(R.string.book_progress, formatClock(state.positionMs), formatClock(book.totalDurationMs)), style = ChapterTheme.typography.time, color = colors.onSurfaceMuted)
        } else {
            Text(
                if (book.status == BookStatus.FINISHED) stringResource(R.string.book_finished) + " · " + durationText else durationText,
                style = ChapterTheme.typography.time,
                color = colors.onSurfaceMuted,
            )
        }
        Spacer(Modifier.height(12.dp))
        if (book.isMissing) {
            Text(stringResource(R.string.book_missing), style = ChapterTheme.typography.body, color = colors.error, textAlign = TextAlign.Center)
        } else {
            val label = when {
                state.isPlaying -> R.string.book_pause
                book.status == BookStatus.FINISHED -> R.string.book_start_again
                state.isCurrent || book.status == BookStatus.IN_PROGRESS -> R.string.book_resume
                else -> R.string.book_play
            }
            PillButton(stringResource(label), onPlay, Modifier.fillMaxWidth(0.7f))
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun LazyListScope.chapterItems(chapters: List<Chapter>, currentIndex: Int, onChapter: (Chapter) -> Unit) {
    itemsIndexed(chapters, key = { _, c -> "c${c.id}" }) { index, chapter ->
        GroupedRow(index, chapters.size) {
            ChapterListRow(
                number = index + 1,
                count = chapters.size,
                title = chapter.title,
                trailing = formatClock(chapter.durationMs),
                isCurrent = index == currentIndex,
                onClick = { onChapter(chapter) },
            )
        }
    }
}

private fun LazyListScope.bookmarkItems(bookmarks: List<Bookmark>, onBookmark: (Bookmark) -> Unit) {
    itemsIndexed(bookmarks, key = { _, b -> "b${b.id}" }) { index, bookmark ->
        GroupedRow(index, bookmarks.size) {
            ChapterListRow(
                number = index + 1,
                count = bookmarks.size,
                title = bookmark.title ?: formatClock(bookmark.globalPositionMs),
                subtitle = bookmark.note,
                trailing = formatClock(bookmark.globalPositionMs),
                isCurrent = false,
                onClick = { onBookmark(bookmark) },
            )
        }
    }
}

/** One row of a One UI card group spread across lazy items (rounded outer corners, inset dividers). */
@Composable
private fun GroupedRow(index: Int, count: Int, content: @Composable () -> Unit) {
    val r = 26.dp
    val shape = RoundedCornerShape(
        topStart = if (index == 0) r else 0.dp, topEnd = if (index == 0) r else 0.dp,
        bottomStart = if (index == count - 1) r else 0.dp, bottomEnd = if (index == count - 1) r else 0.dp,
    )
    Column(Modifier.padding(horizontal = 16.dp).clip(shape).background(ChapterTheme.colors.card)) {
        content()
        if (index < count - 1) HorizontalDivider(Modifier.padding(start = 60.dp, end = 20.dp), color = ChapterTheme.colors.divider)
    }
}

internal val PreviewBook = Book(1, "The Long Voyage", "A. Writer", "N. Reader", null, null, null, null, null, "c://1", null, 36_000_000, 0, null, BookStatus.IN_PROGRESS, null, false, false)
internal val PreviewChapters = listOf("Departure", "At Sea", "The Storm", "Landfall").mapIndexed { i, t -> Chapter(i.toLong(), 1, 1, t, 0, 1_800_000, i * 1_800_000L) }

@PreviewLightDark
@Composable
private fun BookDetailPreview() {
    ChapterTheme {
        BookDetailScreen(
            BookDetailUiState.Ready(PreviewBook, PreviewChapters, emptyList(), isCurrent = true, isPlaying = false, currentChapterIndex = 1, positionMs = 2_400_000),
            onBack = {}, onPlay = {}, onChapter = {}, onBookmark = {},
        )
    }
}

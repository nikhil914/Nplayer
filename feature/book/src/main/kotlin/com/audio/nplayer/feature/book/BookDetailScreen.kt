package com.audio.nplayer.feature.book

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.PillButton
import com.audio.nplayer.core.designsystem.component.formatDuration
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookStatus

@Composable
internal fun BookDetailRoute(onBack: () -> Unit, viewModel: BookDetailViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BookDetailScreen(state = state, onBack = onBack, onPlay = viewModel::onPlayClicked)
}

/** M3: cover, title, author, length and Play/Resume. The full detail screen arrives in M6. */
@Composable
internal fun BookDetailScreen(state: BookDetailUiState, onBack: () -> Unit, onPlay: () -> Unit) {
    val title = (state as? BookDetailUiState.Ready)?.book?.title ?: stringResource(R.string.book_title_placeholder)
    LargeTitleScaffold(title = title, onNavigateUp = onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            when (state) {
                BookDetailUiState.Loading -> Unit
                BookDetailUiState.NotFound -> item { EmptyState(ChapterIcons.MenuBook, stringResource(R.string.book_not_found)) }
                is BookDetailUiState.Ready -> item { BookHeader(state, onPlay) }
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
        Text(formatDuration(book.totalDurationMs), style = ChapterTheme.typography.time, color = colors.onSurfaceMuted)
        Spacer(Modifier.height(12.dp))
        if (book.isMissing) {
            Text(stringResource(R.string.book_missing), style = ChapterTheme.typography.body, color = colors.error, textAlign = TextAlign.Center)
        } else {
            val label = when {
                state.isPlaying -> R.string.book_pause
                state.isCurrent || book.status == BookStatus.IN_PROGRESS -> R.string.book_resume
                else -> R.string.book_play
            }
            PillButton(stringResource(label), onPlay, Modifier.fillMaxWidth(0.7f))
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.book_more_coming), style = ChapterTheme.typography.caption, color = colors.onSurfaceMuted, textAlign = TextAlign.Center)
    }
}

@PreviewLightDark
@Composable
private fun BookDetailPreview() {
    ChapterTheme {
        BookDetailScreen(
            BookDetailUiState.Ready(
                Book(1, "The Long Voyage", "A. Writer", "N. Reader", null, null, null, null, null, "c://1", null, 36_000_000, 0, null, BookStatus.IN_PROGRESS, null, false, false),
                isCurrent = false, isPlaying = false,
            ),
            onBack = {}, onPlay = {},
        )
    }
}

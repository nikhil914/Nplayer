package com.audio.nplayer.feature.book

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

@Composable
internal fun BookDetailRoute(onBack: () -> Unit, viewModel: BookDetailViewModel = hiltViewModel()) {
    BookDetailScreen(bookId = viewModel.bookId, onBack = onBack)
}

@Composable
internal fun BookDetailScreen(bookId: Long, onBack: () -> Unit) {
    LargeTitleScaffold(title = stringResource(R.string.book_title_placeholder), onNavigateUp = onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item {
                EmptyState(
                    icon = ChapterIcons.MenuBook,
                    title = stringResource(R.string.book_placeholder_title),
                    body = stringResource(R.string.book_placeholder_body, bookId),
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun BookDetailPreview() {
    ChapterTheme { BookDetailScreen(bookId = 1, onBack = {}) }
}

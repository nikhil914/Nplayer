package com.audio.nplayer.feature.settings.hidden

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.feature.settings.R

@Composable
internal fun HiddenBooksRoute(onBack: () -> Unit, viewModel: HiddenBooksViewModel = hiltViewModel()) {
    val books by viewModel.books.collectAsStateWithLifecycle()
    LargeTitleScaffold(title = stringResource(R.string.settings_hidden_books), onNavigateUp = onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottomContentPadding())) {
            val list = books ?: return@LazyColumn
            if (list.isEmpty()) {
                item("empty") { EmptyState(icon = ChapterIcons.Hide, title = stringResource(R.string.settings_hidden_books_empty)) }
                return@LazyColumn
            }
            item("books") {
                CardGroup {
                    list.forEach { book ->
                        row {
                            ListRow(title = book.title, summary = book.author) {
                                Spacer(Modifier.width(8.dp))
                                TextButton(onClick = { viewModel.unhide(book.id) }) {
                                    Text(stringResource(R.string.settings_unhide), color = ChapterTheme.colors.accentText)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

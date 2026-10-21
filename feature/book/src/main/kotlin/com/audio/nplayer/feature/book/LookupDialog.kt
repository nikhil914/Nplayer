package com.audio.nplayer.feature.book

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

/** Open Library matches for a book: tap one to use its cover and details. */
@Composable
internal fun LookupDialog(state: LookupState, onPick: (com.audio.nplayer.core.remote.LookupCandidate) -> Unit, onDismiss: () -> Unit) {
    val muted = ChapterTheme.colors.onSurfaceMuted
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ChapterTheme.shapes.dialog,
        containerColor = ChapterTheme.colors.sheet,
        title = { Text(stringResource(R.string.book_lookup_title), style = ChapterTheme.typography.topBarTitle) },
        text = {
            when (state) {
                LookupState.Searching, LookupState.Applying -> Column {
                    Text(stringResource(if (state == LookupState.Searching) R.string.book_lookup_searching else R.string.book_lookup_applying), style = ChapterTheme.typography.body)
                    Spacer(Modifier.size(12.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = ChapterTheme.colors.accent)
                }
                LookupState.Offline -> Text(stringResource(R.string.book_lookup_offline), style = ChapterTheme.typography.body)
                is LookupState.Results -> if (state.candidates.isEmpty()) {
                    Text(stringResource(R.string.book_lookup_none), style = ChapterTheme.typography.body)
                } else {
                    Column {
                        Text(stringResource(R.string.book_lookup_hint), style = ChapterTheme.typography.listSubtitle, color = muted)
                        LazyColumn(Modifier.heightIn(max = 360.dp)) {
                            items(state.candidates, key = { it.workKey }) { c ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { onPick(c) }.padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    BookCover(coverUri = c.thumbnail, title = c.title, modifier = Modifier.size(56.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(c.title, style = ChapterTheme.typography.body, maxLines = 2)
                                        val sub = listOfNotNull(c.author, c.year?.toString()).joinToString(" · ")
                                        if (sub.isNotEmpty()) Text(sub, style = ChapterTheme.typography.listSubtitle, color = muted, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.book_lookup_close), color = ChapterTheme.colors.accent) } },
    )
}

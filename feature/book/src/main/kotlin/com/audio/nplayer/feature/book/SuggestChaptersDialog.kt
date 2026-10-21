package com.audio.nplayer.feature.book

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.scanner.audio.SuggestState

/** "Suggest chapters": explain → progress → review the marks → apply or discard. */
@Composable
internal fun SuggestChaptersDialog(
    state: SuggestState,
    onStart: () -> Unit,
    onApply: (List<Long>) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val muted = ChapterTheme.colors.onSurfaceMuted
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ChapterTheme.shapes.dialog,
        containerColor = ChapterTheme.colors.sheet,
        title = { Text(stringResource(R.string.book_suggest_title), style = ChapterTheme.typography.topBarTitle) },
        text = {
            when (state) {
                SuggestState.Idle -> Text(stringResource(R.string.book_suggest_body), style = ChapterTheme.typography.body)
                is SuggestState.Running -> Column {
                    Text(stringResource(R.string.book_suggest_running, (state.progress * 100).toInt()), style = ChapterTheme.typography.body)
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth(), color = ChapterTheme.colors.accent)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.book_suggest_running_hint), style = ChapterTheme.typography.listSubtitle, color = muted)
                }
                is SuggestState.Ready -> Column {
                    Text(pluralStringResource(R.plurals.book_suggest_found, state.startsMs.size, state.startsMs.size), style = ChapterTheme.typography.body)
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        itemsIndexed(state.startsMs) { i, start ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                Text(stringResource(R.string.book_suggest_chapter_name, i + 1), Modifier.weight(1f), style = ChapterTheme.typography.body)
                                Text(formatClock(start), style = ChapterTheme.typography.body, color = muted)
                            }
                        }
                    }
                }
                SuggestState.Failed -> Text(stringResource(R.string.book_suggest_failed), style = ChapterTheme.typography.body)
            }
        },
        confirmButton = {
            when (state) {
                SuggestState.Idle, SuggestState.Failed -> TextButton(onClick = onStart) { Text(stringResource(R.string.book_suggest_start), color = ChapterTheme.colors.accent) }
                is SuggestState.Ready -> TextButton(onClick = { onApply(state.startsMs) }) { Text(stringResource(R.string.book_suggest_apply), color = ChapterTheme.colors.accent) }
                is SuggestState.Running -> TextButton(onClick = onDismiss) { Text(stringResource(R.string.book_suggest_hide), color = ChapterTheme.colors.accent) }
            }
        },
        dismissButton = {
            TextButton(onClick = if (state is SuggestState.Running || state is SuggestState.Ready) onCancel else onDismiss) {
                val label = when (state) {
                    is SuggestState.Ready -> R.string.book_suggest_discard
                    else -> R.string.book_suggest_cancel
                }
                Text(stringResource(label), color = muted)
            }
        },
    )
}

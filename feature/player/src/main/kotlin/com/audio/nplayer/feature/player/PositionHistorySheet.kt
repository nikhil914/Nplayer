package com.audio.nplayer.feature.player

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.HistoryPoint
import com.audio.nplayer.core.model.indexAtGlobal

/** Places in this book the listener was at before, newest first; a tap goes there. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PositionHistorySheet(points: List<HistoryPoint>, chapters: List<Chapter>, onDismiss: () -> Unit, onSeek: (Long) -> Unit) {
    val colors = ChapterTheme.colors
    val now = remember { System.currentTimeMillis() }
    ModalBottomSheet(onDismissRequest = onDismiss, shape = ChapterTheme.shapes.sheet, containerColor = colors.sheet) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Text(
                stringResource(R.string.player_position_history),
                style = ChapterTheme.typography.label,
                color = colors.onSurfaceMuted,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            if (points.isEmpty()) {
                Text(
                    stringResource(R.string.history_empty),
                    style = ChapterTheme.typography.body,
                    color = colors.onSurface,
                    modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp),
                )
            }
            LazyColumn {
                items(points) { point ->
                    val chapter = chapters.takeIf { it.size > 1 }?.let { it.getOrNull(it.indexAtGlobal(point.positionMs))?.title }
                    val clock = formatClock(point.positionMs)
                    val ago = DateUtils.getRelativeTimeSpanString(point.at, now, DateUtils.MINUTE_IN_MILLIS).toString()
                    ListRow(
                        title = if (chapter != null) stringResource(R.string.player_book_author, clock, chapter) else clock,
                        summary = stringResource(R.string.player_book_author, stringResource(point.kind.labelRes), ago),
                        onClick = { onSeek(point.positionMs) },
                    )
                }
            }
        }
    }
}

private val HistoryPoint.Kind.labelRes: Int
    get() = when (this) {
        HistoryPoint.Kind.STOPPED -> R.string.history_stopped
        HistoryPoint.Kind.JUMPED_FROM -> R.string.history_jumped
        HistoryPoint.Kind.SLEEP_STOPPED -> R.string.history_sleep_stopped
        HistoryPoint.Kind.LAST_TOUCH -> R.string.history_last_touch
    }

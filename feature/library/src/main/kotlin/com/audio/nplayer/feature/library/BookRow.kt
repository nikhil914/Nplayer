package com.audio.nplayer.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.component.formatDuration
import com.audio.nplayer.core.designsystem.component.formatTimeLeft
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.BookStatus

/** Books tab row: cover, title, author, progress bar, "3h 12m left". Missing books are dimmed. */
@Composable
internal fun BookRow(item: BookListItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChapterTheme.colors
    val book = item.book
    val started = item.globalPositionMs > 0 || book.status != BookStatus.NOT_STARTED
    val timeText = when {
        book.status == BookStatus.FINISHED -> stringResource(R.string.library_book_finished)
        started -> formatTimeLeft(item.remainingMs)
        else -> formatDuration(book.totalDurationMs)
    }
    val missingText = stringResource(R.string.library_book_missing)
    val description = listOfNotNull(book.title, book.author, timeText, missingText.takeIf { book.isMissing }).joinToString(", ")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.card)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                onClick { onClick(); true }
            }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .alpha(if (book.isMissing) 0.45f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookCover(book.coverUri, book.title, Modifier.size(64.dp), shape = ChapterTheme.shapes.artworkSmall)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(book.title, style = ChapterTheme.typography.listTitle, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            book.author?.let {
                Text(it, style = ChapterTheme.typography.listSubtitle, color = colors.onSurfaceMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (started) {
                    LinearProgressIndicator(
                        progress = { item.progress },
                        modifier = Modifier.weight(1f).height(3.dp),
                        color = colors.accent,
                        trackColor = colors.progressTrack,
                        drawStopIndicator = {},
                        gapSize = 0.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = if (book.isMissing) missingText else timeText,
                    style = ChapterTheme.typography.time,
                    color = if (book.isMissing) colors.error else colors.onSurfaceMuted,
                )
            }
        }
    }
}

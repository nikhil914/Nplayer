package com.audio.nplayer.feature.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.component.ChapterProgressBar
import com.audio.nplayer.core.designsystem.component.formatDuration
import com.audio.nplayer.core.designsystem.component.formatTimeLeft
import com.audio.nplayer.core.designsystem.component.PlayDisc
import com.audio.nplayer.core.designsystem.component.PlayDiscState
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.designsystem.R as DesignR

/** "3h 12m left" / total length / Finished / Missing. */
@Composable
internal fun BookListItem.timeText(): String {
    val started = globalPositionMs > 0 || book.status == BookStatus.IN_PROGRESS
    return when {
        book.isMissing -> stringResource(R.string.library_book_missing)
        book.status == BookStatus.FINISHED -> stringResource(R.string.library_book_finished)
        started -> formatTimeLeft(remainingMs)
        else -> formatDuration(book.totalDurationMs)
    }
}

private val BookListItem.isFinished: Boolean
    get() = !book.isMissing && book.status == BookStatus.FINISHED

/** In progress (accent bar) or finished (full tertiary bar). */
private val BookListItem.showsProgress: Boolean
    get() = !book.isMissing && (isFinished || globalPositionMs > 0 || book.status == BookStatus.IN_PROGRESS)

/** Missing → error, finished → tertiary (paired with the full teal bar), in progress → onSurface. */
@Composable
private fun BookListItem.timeColor() = when {
    book.isMissing -> ChapterTheme.colors.error
    isFinished -> ChapterTheme.colors.tertiary
    showsProgress -> ChapterTheme.colors.onSurface
    else -> ChapterTheme.colors.onSurfaceMuted
}

@Composable
private fun Modifier.bookSemantics(
    item: BookListItem,
    selected: Boolean?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    playState: PlayDiscState? = null,
    onPlay: () -> Unit = {},
): Modifier {
    val description = listOfNotNull(item.book.title, item.book.author, item.timeText()).joinToString(", ")
    val selectLabel = stringResource(R.string.library_select)
    // The row is one TalkBack target, so its play button is offered as a custom action.
    val playLabel = playState?.let { playLabel(it, item.book.title) }
    return clearAndSetSemantics {
        contentDescription = description
        if (selected != null) this.selected = selected
        onClick { onClick(); true }
        onLongClick(label = selectLabel) { onLongClick(); true }
        if (playLabel != null) customActions = listOf(CustomAccessibilityAction(playLabel) { onPlay(); true })
    }
}

@Composable
private fun playLabel(state: PlayDiscState, title: String): String = when (state) {
    PlayDiscState.PLAY -> stringResource(DesignR.string.cd_play_book, title)
    PlayDiscState.PAUSE -> stringResource(DesignR.string.cd_pause_book, title)
    PlayDiscState.REPLAY -> stringResource(DesignR.string.cd_replay_book, title)
}

/** List row: cover, title, author, progress bar, "3h 12m left". [selected] non-null shows a checkbox. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BookRow(
    item: BookListItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    onLongClick: () -> Unit = {},
    /** Trailing one-tap play button; null hides it. */
    playState: PlayDiscState? = null,
    onPlay: () -> Unit = {},
) {
    val colors = ChapterTheme.colors
    val book = item.book
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (selected == true) colors.accentContainer else colors.card)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .bookSemantics(item, selected, onClick, onLongClick, playState, onPlay)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .alpha(if (book.isMissing) 0.45f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected != null) {
            Checkbox(checked = selected, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = colors.accent))
            Spacer(Modifier.width(8.dp))
        }
        BookCover(book.coverUri, book.title, Modifier.size(56.dp), shape = ChapterTheme.shapes.artworkRow)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(book.title, style = ChapterTheme.typography.listTitle, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
            book.author?.let {
                Text(it, style = ChapterTheme.typography.listSubtitle, color = colors.onSurfaceMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.showsProgress) {
                    ProgressLine(item, Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                }
                Text(item.timeText(), style = ChapterTheme.typography.time, color = item.timeColor())
            }
        }
        if (playState != null) {
            Spacer(Modifier.width(4.dp))
            PlayDisc(playState, book.title, onClick = onPlay)
        }
    }
}

/** Grid cell: square cover, title, author, progress. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BookGridItem(
    item: BookListItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    onLongClick: () -> Unit = {},
    playState: PlayDiscState? = null,
    onPlay: () -> Unit = {},
) {
    val colors = ChapterTheme.colors
    val book = item.book
    Column(
        modifier
            .clip(ChapterTheme.shapes.artwork)
            .background(if (selected == true) colors.accentContainer else androidx.compose.ui.graphics.Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .bookSemantics(item, selected, onClick, onLongClick, playState?.takeIf { book.status == BookStatus.IN_PROGRESS || it == PlayDiscState.PAUSE }, onPlay)
            .padding(6.dp)
            .alpha(if (book.isMissing) 0.45f else 1f),
    ) {
        Box {
            BookCover(book.coverUri, book.title, Modifier.fillMaxWidth().aspectRatio(1f))
            if (selected != null) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(checkedColor = colors.accent, uncheckedColor = colors.onSurface),
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).background(colors.card.copy(alpha = 0.7f), ChapterTheme.shapes.pill),
                )
            }
            // Only books in progress get the play glyph, to keep the grid calm.
            if (playState != null && (book.status == BookStatus.IN_PROGRESS || playState == PlayDiscState.PAUSE)) {
                PlayDisc(playState, book.title, onClick = onPlay, diameter = 36.dp, modifier = Modifier.align(Alignment.BottomEnd))
            }
        }
        if (item.showsProgress) {
            Spacer(Modifier.height(6.dp))
            ProgressLine(item, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(6.dp))
        Text(book.title, style = ChapterTheme.typography.label, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        book.author?.let { Text(it, style = ChapterTheme.typography.caption, color = colors.onSurfaceMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        Text(item.timeText(), style = ChapterTheme.typography.caption, color = item.timeColor())
    }
}

@Composable
private fun ProgressLine(item: BookListItem, modifier: Modifier) {
    ChapterProgressBar(progress = { item.progress }, modifier = modifier, finished = item.isFinished)
}

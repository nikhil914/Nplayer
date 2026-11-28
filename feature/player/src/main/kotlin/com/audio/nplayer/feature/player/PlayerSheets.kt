package com.audio.nplayer.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.ChapterListRow
import com.audio.nplayer.core.designsystem.component.PillButton
import com.audio.nplayer.core.designsystem.component.PillTabRow
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.media.logic.Speed
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.SpeedScope

/** Chapters & bookmarks sheet: two tabs; current chapter highlighted and scrolled into view. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChaptersSheet(
    state: PlayerUiState,
    onDismiss: () -> Unit,
    onChapter: (Chapter) -> Unit,
    onBookmark: (Bookmark) -> Unit,
    onEditBookmark: (Bookmark, String, String) -> Unit,
    onDeleteBookmark: (Bookmark) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = ChapterTheme.shapes.sheet,
        containerColor = ChapterTheme.colors.sheet,
    ) {
        PillTabRow(
            labels = listOf(stringResource(R.string.player_chapters), stringResource(R.string.player_bookmarks)),
            selectedIndex = tab,
            onSelect = { tab = it },
        )
        Spacer(Modifier.height(8.dp))
        when (tab) {
            0 -> ChapterList(state.chapters, state.currentChapterIndex, onChapter)
            else -> BookmarkList(state.bookmarks, onBookmark, onEdit = { editing = it.id })
        }
    }
    val bookmark = state.bookmarks.firstOrNull { it.id == editing }
    if (bookmark != null) {
        BookmarkDialog(
            title = stringResource(R.string.player_bookmark_edit),
            initialTitle = bookmark.title,
            initialNote = bookmark.note,
            showTitle = true,
            onDismiss = { editing = null },
            onSave = { title, note -> onEditBookmark(bookmark, title, note); editing = null },
            onDelete = { onDeleteBookmark(bookmark); editing = null },
        )
    }
}

@Composable
private fun ChapterList(chapters: List<Chapter>, current: Int, onChapter: (Chapter) -> Unit) {
    val listState = rememberLazyListState()
    LaunchedEffect(current) { if (current > 0) listState.scrollToItem((current - 2).coerceAtLeast(0)) }
    LazyColumn(state = listState, modifier = Modifier.navigationBarsPadding()) {
        itemsIndexed(chapters, key = { _, c -> c.id }) { i, chapter ->
            ChapterListRow(
                number = i + 1,
                count = chapters.size,
                title = chapter.title,
                trailing = formatClock(chapter.durationMs),
                isCurrent = i == current,
                onClick = { onChapter(chapter) },
                modifier = Modifier.background(ChapterTheme.colors.sheet),
            )
            if (i < chapters.lastIndex) HorizontalDivider(Modifier.padding(start = 60.dp, end = 20.dp), color = ChapterTheme.colors.divider)
        }
    }
}

@Composable
private fun BookmarkList(bookmarks: List<Bookmark>, onBookmark: (Bookmark) -> Unit, onEdit: (Bookmark) -> Unit) {
    if (bookmarks.isEmpty()) {
        Text(
            stringResource(R.string.player_bookmarks_empty),
            style = ChapterTheme.typography.body,
            color = ChapterTheme.colors.onSurfaceMuted,
            modifier = Modifier.padding(24.dp).navigationBarsPadding(),
        )
        return
    }
    LazyColumn(Modifier.navigationBarsPadding()) {
        itemsIndexed(bookmarks, key = { _, b -> b.id }) { i, b ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChapterListRow(
                    number = i + 1,
                    count = bookmarks.size,
                    title = b.title ?: formatClock(b.globalPositionMs),
                    subtitle = b.note,
                    trailing = formatClock(b.globalPositionMs),
                    isCurrent = false,
                    onClick = { onBookmark(b) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onEdit(b) }) {
                    ChapterIconImage(ChapterIcons.Edit, contentDescription = stringResource(R.string.player_bookmark_edit), tint = ChapterTheme.colors.onSurfaceMuted)
                }
            }
            if (i < bookmarks.lastIndex) HorizontalDivider(Modifier.padding(start = 60.dp, end = 20.dp), color = ChapterTheme.colors.divider)
        }
    }
}

/** 0.5×–3.0× in 0.05 steps, presets, apply to this book or as the default. Pitch stays natural. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpeedSheet(current: Float, onDismiss: () -> Unit, onApply: (Float, SpeedScope) -> Unit) {
    val colors = ChapterTheme.colors
    var speed by rememberSaveable { mutableFloatStateOf(Speed.normalize(current)) }
    ModalBottomSheet(onDismissRequest = onDismiss, shape = ChapterTheme.shapes.sheet, containerColor = colors.sheet) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.player_speed), style = ChapterTheme.typography.label, color = colors.onSurfaceMuted)
            Text(stringResource(R.string.player_speed_value, formatSpeed(speed)), style = ChapterTheme.typography.largeTitle, color = colors.onSurface)
            Slider(
                value = speed,
                onValueChange = { speed = Speed.normalize(it) },
                valueRange = Speed.MIN..Speed.MAX,
                steps = ((Speed.MAX - Speed.MIN) / Speed.STEP).toInt() - 1,
                colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent, inactiveTrackColor = colors.progressTrack, activeTickColor = colors.accent.copy(alpha = 0f), inactiveTickColor = colors.progressTrack.copy(alpha = 0f)),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Speed.PRESETS.forEach { preset ->
                    FilterChip(
                        selected = speed == preset,
                        onClick = { speed = preset },
                        label = { Text(formatSpeed(preset), style = ChapterTheme.typography.time) },
                        shape = ChapterTheme.shapes.pill,
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.accent, selectedLabelColor = colors.onAccent),
                    )
                }
            }
            PillButton(stringResource(R.string.player_speed_this_book), { onApply(speed, SpeedScope.THIS_BOOK) }, Modifier.fillMaxWidth())
            TextButton(onClick = { onApply(speed, SpeedScope.DEFAULT) }) {
                Text(stringResource(R.string.player_speed_default), color = colors.accentText, style = ChapterTheme.typography.label)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
internal fun BookmarkDialog(
    title: String,
    initialTitle: String?,
    initialNote: String?,
    showTitle: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by rememberSaveable { mutableStateOf(initialTitle.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(initialNote.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ChapterTheme.shapes.dialog,
        containerColor = ChapterTheme.colors.sheet,
        title = { Text(title, style = ChapterTheme.typography.topBarTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showTitle) OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.player_bookmark_title)) }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.player_bookmark_note)) }, minLines = 2)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, note) }) { Text(stringResource(R.string.player_save), color = ChapterTheme.colors.accentText) }
        },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = it) { Text(stringResource(R.string.player_delete), color = ChapterTheme.colors.error) } }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.player_cancel), color = ChapterTheme.colors.onSurfaceMuted) }
            }
        },
    )
}

internal val PreviewPlayerState = PlayerUiState(
    nowPlaying = PreviewNowPlaying,
    chapters = listOf("Departure", "At Sea", "The Storm", "Landfall").mapIndexed { i, t -> Chapter(i.toLong(), 1, 1, t, 0, 1_800_000, i * 1_800_000L) },
    currentChapterIndex = 2,
)

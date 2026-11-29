package com.audio.nplayer.feature.player

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audio.nplayer.core.designsystem.component.ChapterProgressBar
import com.audio.nplayer.core.designsystem.component.PillButton
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.component.formatTimeLeft
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.media.logic.Speed
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.SpeedScope
import kotlinx.coroutines.launch

/** A row of the chapters & bookmarks timeline. */
private sealed interface TimelineItem {
    val key: String

    data class ChapterItem(val index: Int, val chapter: Chapter) : TimelineItem {
        override val key get() = "c${chapter.id}"
    }

    data class MarkItem(val bookmark: Bookmark) : TimelineItem {
        override val key get() = "b${bookmark.id}"
    }
}

/** Search appears for books with at least this many chapters. */
private const val SEARCH_MIN_CHAPTERS = 20

/**
 * Chapters & bookmarks (Appendix 2 §4.4): one timeline with bookmarks under the chapter they
 * belong to, a Bookmarks filter, search for long books and a "Now" pill when the current
 * chapter is scrolled away. Tap a chapter or bookmark = play there and close.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChaptersSheet(
    state: PlayerUiState,
    startOnBookmarks: Boolean,
    onDismiss: () -> Unit,
    onChapter: (Chapter) -> Unit,
    onBookmark: (Bookmark) -> Unit,
    onEditBookmark: (Bookmark, String, String) -> Unit,
    onDeleteBookmark: (Bookmark) -> Unit,
) {
    val colors = ChapterTheme.colors
    val hasChapters = state.chapters.isNotEmpty()
    var bookmarksOnly by rememberSaveable { mutableStateOf(startOnBookmarks || !hasChapters) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    val rows = remember(state.chapters, state.bookmarks, bookmarksOnly, query) {
        timeline(state.chapters, state.bookmarks, bookmarksOnly, query.trim())
    }
    val currentItem = rows.indexOfFirst { it is TimelineItem.ChapterItem && it.index == state.currentChapterIndex }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(bookmarksOnly) { if (currentItem > 0) listState.scrollToItem((currentItem - 2).coerceAtLeast(0)) }
    val nowOffScreen by remember(currentItem) {
        derivedStateOf { currentItem >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == currentItem } }
    }
    val nowBelow by remember(currentItem) { derivedStateOf { listState.firstVisibleItemIndex < currentItem } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = ChapterTheme.shapes.sheet,
        containerColor = colors.sheet,
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.player_chapters), style = ChapterTheme.typography.topBarTitle, color = colors.onSurface, modifier = Modifier.weight(1f))
                if (state.chapters.size >= SEARCH_MIN_CHAPTERS) {
                    IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                        ChapterIconImage(ChapterIcons.Search, contentDescription = stringResource(R.string.chapters_search), tint = colors.onSurfaceMuted)
                    }
                }
            }
            if (searching) {
                val focus = remember { FocusRequester() }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.chapters_search)) },
                    shape = ChapterTheme.shapes.pill,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).focusRequester(focus),
                )
                LaunchedEffect(Unit) { focus.requestFocus() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                if (hasChapters) {
                    FilterPill(selected = !bookmarksOnly, onClick = { bookmarksOnly = false }) {
                        Text(stringResource(R.string.chapters_all), style = ChapterTheme.typography.label)
                    }
                }
                FilterPill(selected = bookmarksOnly, onClick = { bookmarksOnly = true }) {
                    Text(stringResource(R.string.player_bookmarks), style = ChapterTheme.typography.label)
                    if (state.bookmarks.isNotEmpty()) {
                        Text(" ${state.bookmarks.size}", style = ChapterTheme.typography.time)
                    }
                }
            }
        }
        Box {
            when {
                rows.isEmpty() && bookmarksOnly && query.isBlank() -> Text(
                    stringResource(R.string.player_bookmarks_empty),
                    style = ChapterTheme.typography.body,
                    color = colors.onSurfaceMuted,
                    modifier = Modifier.padding(24.dp).navigationBarsPadding(),
                )
                rows.isEmpty() -> Text(
                    stringResource(R.string.chapters_no_match),
                    style = ChapterTheme.typography.body,
                    color = colors.onSurfaceMuted,
                    modifier = Modifier.padding(24.dp).navigationBarsPadding(),
                )
                else -> LazyColumn(state = listState, modifier = Modifier.navigationBarsPadding()) {
                    items(rows, key = { it.key }) { item ->
                        when (item) {
                            is TimelineItem.ChapterItem -> TimelineChapterRow(
                                number = item.index + 1,
                                count = state.chapters.size,
                                chapter = item.chapter,
                                isCurrent = item.index == state.currentChapterIndex,
                                played = item.index < state.currentChapterIndex,
                                positionMs = state.chapterPositionMs,
                                speed = state.nowPlaying?.speed ?: 1f,
                                onTap = { onChapter(item.chapter) },
                            )
                            is TimelineItem.MarkItem -> TimelineBookmarkRow(
                                bookmark = item.bookmark,
                                indent = !bookmarksOnly,
                                onTap = { onBookmark(item.bookmark) },
                                onHold = { editing = item.bookmark.id },
                            )
                        }
                    }
                }
            }
            if (nowOffScreen && rows.isNotEmpty()) {
                Surface(
                    onClick = { scope.launch { listState.animateScrollToItem((currentItem - 2).coerceAtLeast(0)) } },
                    shape = ChapterTheme.shapes.pill,
                    color = colors.inverseSurface,
                    contentColor = colors.inverseOnSurface,
                    shadowElevation = 4.dp,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp).heightIn(min = 40.dp),
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        ChapterIconImage(
                            ChapterIcons.ExpandMore,
                            contentDescription = null,
                            tint = colors.inverseOnSurface,
                            modifier = Modifier.size(18.dp).graphicsLayer { if (!nowBelow) rotationZ = 180f },
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.chapters_now), style = ChapterTheme.typography.label, color = colors.inverseOnSurface)
                    }
                }
            }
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

private fun timeline(chapters: List<Chapter>, bookmarks: List<Bookmark>, bookmarksOnly: Boolean, query: String): List<TimelineItem> = buildList {
    fun Bookmark.matches() = query.isEmpty() ||
        title?.contains(query, ignoreCase = true) == true || note?.contains(query, ignoreCase = true) == true
    val sorted = bookmarks.sortedBy { it.globalPositionMs }
    if (bookmarksOnly || chapters.isEmpty()) {
        sorted.filter { it.matches() }.forEach { add(TimelineItem.MarkItem(it)) }
        return@buildList
    }
    chapters.forEachIndexed { i, c ->
        val last = i == chapters.lastIndex
        val marks = sorted.filter { it.globalPositionMs >= c.globalStartMs && (it.globalPositionMs < c.globalEndMs || last) }
        val chapterMatches = query.isEmpty() || c.title.contains(query, ignoreCase = true)
        val shownMarks = if (query.isEmpty()) marks else marks.filter { it.matches() }
        if (chapterMatches || shownMarks.isNotEmpty()) {
            add(TimelineItem.ChapterItem(i, c))
            shownMarks.forEach { add(TimelineItem.MarkItem(it)) }
        }
    }
}

@Composable
private fun FilterPill(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val colors = ChapterTheme.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Row(verticalAlignment = Alignment.CenterVertically) { content() } },
        shape = ChapterTheme.shapes.pill,
        modifier = Modifier.heightIn(min = 40.dp),
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.secondaryContainer, selectedLabelColor = colors.onSecondaryContainer),
    )
}

@Composable
private fun TimelineChapterRow(
    number: Int,
    count: Int,
    chapter: Chapter,
    isCurrent: Boolean,
    played: Boolean,
    positionMs: Long,
    speed: Float,
    onTap: () -> Unit,
) {
    val colors = ChapterTheme.colors
    val duration = formatClock(chapter.durationMs)
    val description = stringResource(R.string.cd_timeline_chapter, number, count, chapter.title, duration) +
        if (played) ", " + stringResource(R.string.cd_chapter_played) else ""
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isCurrent) colors.accentContainer.copy(alpha = 0.40f) else colors.sheet)
            .clickable(onClick = onTap)
            .clearAndSetSemantics {
                contentDescription = description
                selected = isCurrent
                onClick { onTap(); true }
            }
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.widthIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                number.toString(),
                style = ChapterTheme.typography.time,
                color = if (isCurrent) colors.accentText else colors.onSurfaceMuted,
            )
            if (played) {
                ChapterIconImage(ChapterIcons.Check, contentDescription = null, tint = colors.tertiary, modifier = Modifier.padding(start = 2.dp).size(16.dp))
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(
                chapter.title,
                style = ChapterTheme.typography.listTitle.copy(fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium),
                color = when {
                    isCurrent -> colors.onSurface
                    played -> colors.onSurfaceMuted
                    else -> colors.onSurface
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (isCurrent) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChapterProgressBar(
                        progress = { positionMs.toFloat() / chapter.durationMs.coerceAtLeast(1) },
                        height = 2.dp,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        formatTimeLeft(Speed.remainingAtSpeed((chapter.durationMs - positionMs).coerceAtLeast(0), speed)),
                        style = ChapterTheme.typography.time,
                        color = colors.onSurfaceMuted,
                    )
                }
            }
        }
        Text(duration, style = ChapterTheme.typography.time, color = if (isCurrent) colors.accentText else colors.onSurfaceMuted)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimelineBookmarkRow(bookmark: Bookmark, indent: Boolean, onTap: () -> Unit, onHold: () -> Unit) {
    val colors = ChapterTheme.colors
    val time = formatClock(bookmark.globalPositionMs)
    val text = listOfNotNull(bookmark.note?.takeIf { it.isNotBlank() }, bookmark.title).firstOrNull().orEmpty()
    val description = stringResource(R.string.cd_timeline_bookmark, time, text)
    val editLabel = stringResource(R.string.player_bookmark_edit)
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onTap, onLongClick = onHold, onLongClickLabel = editLabel)
            .clearAndSetSemantics {
                contentDescription = description
                onClick { onTap(); true }
                onLongClick(label = editLabel) { onHold(); true }
            }
            .heightIn(min = 48.dp)
            .padding(start = if (indent) 60.dp else 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChapterIconImage(ChapterIcons.BookmarkFilled, contentDescription = null, tint = colors.accentText, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(time, style = ChapterTheme.typography.time, color = colors.onSurfaceMuted)
        Spacer(Modifier.width(10.dp))
        Text(text, style = ChapterTheme.typography.body, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}

/**
 * Speed popover (Appendix 2 §5.2): a card above the dock, not a sheet. Every change applies at
 * once to the remembered scope; switching the scope re-applies the current speed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpeedPopover(
    current: Float,
    initialAllBooks: Boolean,
    onSpeed: (Float, SpeedScope) -> Unit,
    onScope: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChapterTheme.colors
    var speed by remember { mutableFloatStateOf(Speed.normalize(current)) }
    var allBooks by remember { mutableStateOf(initialAllBooks) }
    val scope = if (allBooks) SpeedScope.DEFAULT else SpeedScope.THIS_BOOK
    fun applySpeed(value: Float) {
        val v = Speed.normalize(value)
        speed = v
        onSpeed(v, scope)
    }
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = colors.sheet,
        contentColor = colors.onSurface,
        shadowElevation = 8.dp,
        modifier = modifier,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton("−", stringResource(R.string.cd_speed_down), enabled = speed > Speed.MIN) { applySpeed(Speed.stepDown(speed)) }
                Text(
                    stringResource(R.string.player_speed_value, formatSpeed(speed)),
                    style = ChapterTheme.typography.displayNumeric.copy(fontSize = 45.sp, lineHeight = 52.sp),
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                StepButton("+", stringResource(R.string.cd_speed_up), enabled = speed < Speed.MAX) { applySpeed(Speed.stepUp(speed)) }
            }
            var dragging by remember { mutableStateOf<Float?>(null) }
            Slider(
                value = dragging ?: speed,
                onValueChange = { dragging = Speed.normalize(it) },
                onValueChangeFinished = { dragging?.let { applySpeed(it) }; dragging = null },
                valueRange = Speed.MIN..Speed.MAX,
                colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent, inactiveTrackColor = colors.progressTrack),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Speed.CHIPS.forEach { preset ->
                    FilterChip(
                        selected = kotlin.math.abs(speed - preset) < 0.001f,
                        onClick = { applySpeed(preset) },
                        label = { Text(formatSpeed(preset), style = ChapterTheme.typography.time) },
                        shape = ChapterTheme.shapes.pill,
                        modifier = Modifier.heightIn(min = 40.dp),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.accent, selectedLabelColor = colors.onAccent),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterPill(selected = !allBooks, onClick = { if (allBooks) { allBooks = false; onScope(false); onSpeed(speed, SpeedScope.THIS_BOOK) } }) {
                    Text(stringResource(R.string.player_speed_this_book), style = ChapterTheme.typography.label)
                }
                FilterPill(selected = allBooks, onClick = { if (!allBooks) { allBooks = true; onScope(true); onSpeed(speed, SpeedScope.DEFAULT) } }) {
                    Text(stringResource(R.string.player_speed_all_books), style = ChapterTheme.typography.label)
                }
            }
        }
    }
}

@Composable
private fun StepButton(symbol: String, description: String, enabled: Boolean, onTap: () -> Unit) {
    val colors = ChapterTheme.colors
    Surface(
        onClick = onTap,
        enabled = enabled,
        shape = ChapterTheme.shapes.pill,
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
        modifier = Modifier.size(48.dp).clearAndSetSemantics {
            contentDescription = description
            if (enabled) onClick { onTap(); true }
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, style = ChapterTheme.typography.topBarTitle, color = if (enabled) colors.onSecondaryContainer else colors.onSurfaceMuted)
        }
    }
}

/**
 * Bookmark note (Appendix 2 §4.5): a compact sheet with the keyboard up, the auto-title as the
 * hint and Save at the field's end. Two taps and typing, all in the lower half.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BookmarkNoteSheet(hint: String, initialNote: String?, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val colors = ChapterTheme.colors
    var note by rememberSaveable { mutableStateOf(initialNote.orEmpty()) }
    val focus = remember { FocusRequester() }
    ModalBottomSheet(onDismissRequest = onDismiss, shape = ChapterTheme.shapes.sheet, containerColor = colors.sheet) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(hint, style = ChapterTheme.typography.label, color = colors.onSurfaceMuted)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = { Text(stringResource(R.string.note_hint)) },
                    maxLines = 4,
                    modifier = Modifier.weight(1f).focusRequester(focus),
                )
                Spacer(Modifier.width(8.dp))
                PillButton(stringResource(R.string.player_save), { onSave(note.trim()) })
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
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

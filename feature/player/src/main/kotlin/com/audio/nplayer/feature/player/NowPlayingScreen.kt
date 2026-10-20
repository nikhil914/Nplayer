package com.audio.nplayer.feature.player

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.component.PillButton
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.media.logic.Speed
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.SpeedScope

/** User actions from Now Playing and its sheets. */
internal class NowPlayingActions(
    val onCollapse: () -> Unit = {},
    val onPlayPause: () -> Unit = {},
    val onSkipBack: () -> Unit = {},
    val onSkipForward: () -> Unit = {},
    val onNextChapter: () -> Unit = {},
    val onPreviousChapter: () -> Unit = {},
    val onSeek: (Long) -> Unit = {},
    val onChapter: (Chapter) -> Unit = {},
    val onBookmark: (Bookmark) -> Unit = {},
    val onSpeed: (Float, SpeedScope) -> Unit = { _, _ -> },
    val onAddBookmark: (String?) -> Unit = {},
    val onEditBookmark: (Bookmark, String, String) -> Unit = { _, _, _ -> },
    val onDeleteBookmark: (Bookmark) -> Unit = {},
    val onRestart: () -> Unit = {},
)

/** M4 Now Playing: chapter-aware progress, transport, speed, bookmarks, chapters. Visual polish in M5. */
@Composable
internal fun NowPlayingScreen(state: PlayerUiState, actions: NowPlayingActions, modifier: Modifier = Modifier) {
    val colors = ChapterTheme.colors
    val now = state.nowPlaying
    var showChapters by rememberSaveable { mutableStateOf(false) }
    var showSpeed by rememberSaveable { mutableStateOf(false) }
    var showBookmarkNote by rememberSaveable { mutableStateOf(false) }

    Box(modifier.fillMaxSize().background(colors.background)) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = actions.onCollapse) {
                    ChapterIconImage(ChapterIcons.ExpandMore, contentDescription = stringResource(R.string.player_collapse))
                }
                Spacer(Modifier.weight(1f))
                Text(stringResource(R.string.player_now_playing), style = ChapterTheme.typography.label, color = colors.onSurfaceMuted)
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(48.dp))
            }
            Spacer(Modifier.height(12.dp))
            BookCover(now?.coverUri, now?.bookTitle.orEmpty(), Modifier.fillMaxWidth(0.8f).aspectRatio(1f))
            Spacer(Modifier.height(20.dp))
            Text(
                now?.bookTitle ?: stringResource(R.string.player_nothing_playing),
                style = ChapterTheme.typography.displayTitle, color = colors.onSurface,
                maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
            now?.author?.let { Text(it, style = ChapterTheme.typography.listSubtitle, color = colors.onSurfaceMuted, maxLines = 1) }
            (state.currentChapter?.title ?: now?.chapterTitle)?.let {
                Text(it, style = ChapterTheme.typography.label, color = colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.weight(1f))
            if (now?.isEnded == true) {
                Text(stringResource(R.string.player_finished), style = ChapterTheme.typography.body, color = colors.onSurfaceMuted)
                Spacer(Modifier.height(8.dp))
                PillButton(stringResource(R.string.player_start_again), actions.onRestart)
                Spacer(Modifier.height(16.dp))
            }
            ProgressSection(state, actions.onSeek)
            Spacer(Modifier.height(8.dp))
            TransportRow(isPlaying = now?.isPlaying == true, actions = actions)
            Spacer(Modifier.height(12.dp))
            SecondaryRow(
                speed = now?.speed ?: 1f,
                onSpeed = { showSpeed = true },
                onBookmark = { actions.onAddBookmark(null) },
                onBookmarkWithNote = { showBookmarkNote = true },
                onChapters = { showChapters = true },
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showChapters) {
        ChaptersSheet(
            state = state,
            onDismiss = { showChapters = false },
            onChapter = { actions.onChapter(it); showChapters = false },
            onBookmark = { actions.onBookmark(it); showChapters = false },
            onEditBookmark = actions.onEditBookmark,
            onDeleteBookmark = actions.onDeleteBookmark,
        )
    }
    if (showSpeed) {
        SpeedSheet(current = now?.speed ?: 1f, onDismiss = { showSpeed = false }, onApply = { speed, scope -> actions.onSpeed(speed, scope); showSpeed = false })
    }
    if (showBookmarkNote) {
        BookmarkDialog(
            title = stringResource(R.string.player_add_bookmark),
            initialTitle = null,
            initialNote = null,
            showTitle = false,
            onDismiss = { showBookmarkNote = false },
            onSave = { _, note -> actions.onAddBookmark(note); showBookmarkNote = false },
        )
    }
}

/** Slider + time labels. Tap the labels to switch chapter ↔ whole-book progress. Remaining time accounts for speed. */
@Composable
private fun ProgressSection(state: PlayerUiState, onSeek: (Long) -> Unit) {
    val colors = ChapterTheme.colors
    val now = state.nowPlaying
    var bookMode by rememberSaveable { mutableStateOf(false) }
    val chapterStart = state.currentChapter?.globalStartMs ?: 0
    val start = if (bookMode) 0 else chapterStart
    val length = (if (bookMode) now?.totalDurationMs else state.chapterDurationMs)?.coerceAtLeast(1) ?: 1
    val position = ((now?.globalPositionMs ?: 0) - start).coerceIn(0, length)
    var dragging by remember { mutableStateOf<Float?>(null) }
    val shown = dragging ?: (position.toFloat() / length)
    val speed = now?.speed ?: 1f
    val shownMs = (shown * length).toLong()

    val sliderLabel = stringResource(R.string.cd_seek_slider)
    Slider(
        value = shown.coerceIn(0f, 1f),
        onValueChange = { dragging = it },
        onValueChangeFinished = {
            dragging?.let { onSeek(start + (it * length).toLong()) }
            dragging = null
        },
        enabled = now != null,
        colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent, inactiveTrackColor = colors.progressTrack),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = sliderLabel },
    )
    val toggleLabel = stringResource(R.string.cd_toggle_progress_mode)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(ChapterTheme.shapes.pill)
            .clickable { bookMode = !bookMode }
            .semantics { contentDescription = toggleLabel; role = Role.Switch }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(formatClock(shownMs), style = ChapterTheme.typography.time, color = colors.onSurfaceMuted)
        Spacer(Modifier.weight(1f))
        Text(
            stringResource(if (bookMode) R.string.player_mode_book else R.string.player_mode_chapter),
            style = ChapterTheme.typography.caption, color = colors.accent,
        )
        Spacer(Modifier.weight(1f))
        Text(
            stringResource(R.string.player_time_remaining, formatClock(Speed.remainingAtSpeed(length - shownMs, speed))),
            style = ChapterTheme.typography.time, color = colors.onSurfaceMuted,
        )
    }
}

@Composable
private fun TransportRow(isPlaying: Boolean, actions: NowPlayingActions) {
    val colors = ChapterTheme.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        TransportButton(ChapterIcons.SkipPrevious, stringResource(R.string.player_previous_chapter), actions.onPreviousChapter)
        TransportButton(ChapterIcons.Replay30, stringResource(R.string.player_rewind_30), actions.onSkipBack)
        FilledIconButton(
            onClick = actions.onPlayPause,
            modifier = Modifier.size(76.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = colors.accent, contentColor = colors.onAccent),
        ) {
            ChapterIconImage(
                if (isPlaying) ChapterIcons.Pause else ChapterIcons.Play,
                contentDescription = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
                modifier = Modifier.size(40.dp),
            )
        }
        TransportButton(ChapterIcons.Forward30, stringResource(R.string.player_forward_30), actions.onSkipForward)
        TransportButton(ChapterIcons.SkipNext, stringResource(R.string.player_next_chapter), actions.onNextChapter)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SecondaryRow(
    speed: Float,
    onSpeed: () -> Unit,
    onBookmark: () -> Unit,
    onBookmarkWithNote: () -> Unit,
    onChapters: () -> Unit,
) {
    val colors = ChapterTheme.colors
    val speedText = formatSpeed(speed)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        val speedLabel = stringResource(R.string.cd_speed, speedText)
        Surface(
            onClick = onSpeed,
            shape = ChapterTheme.shapes.pill,
            color = colors.card,
            modifier = Modifier.sizeIn(minHeight = 48.dp, minWidth = 72.dp).semantics { contentDescription = speedLabel },
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(stringResource(R.string.player_speed_value, speedText), style = ChapterTheme.typography.time, color = colors.onSurface)
            }
        }
        val bookmarkLabel = stringResource(R.string.cd_add_bookmark)
        Box(
            Modifier
                .size(48.dp)
                .clip(ChapterTheme.shapes.pill)
                .combinedClickable(onClick = onBookmark, onLongClick = onBookmarkWithNote, onClickLabel = bookmarkLabel)
                .semantics { contentDescription = bookmarkLabel; role = Role.Button },
            contentAlignment = Alignment.Center,
        ) {
            ChapterIconImage(ChapterIcons.Bookmark, contentDescription = null)
        }
        TransportButton(ChapterIcons.QueueMusic, stringResource(R.string.cd_chapters), onChapters)
    }
}

@Composable
private fun TransportButton(icon: ChapterIcon, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(56.dp)) {
        ChapterIconImage(icon, contentDescription = description, modifier = Modifier.size(30.dp))
    }
}

/** "1.25", "1.5", "2" — no trailing zeros. */
internal fun formatSpeed(speed: Float): String =
    java.math.BigDecimal(Speed.normalize(speed).toDouble()).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

@PreviewLightDark
@Composable
private fun NowPlayingPreview() {
    ChapterTheme { NowPlayingScreen(PreviewPlayerState, NowPlayingActions()) }
}

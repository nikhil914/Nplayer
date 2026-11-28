package com.audio.nplayer.feature.player

import android.os.Build
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.component.CoverBackdrop
import com.audio.nplayer.core.designsystem.component.PillButton
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.component.rememberCoverColors
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.media.logic.Speed
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.PlaybackProblem
import com.audio.nplayer.core.model.SpeedScope
import kotlin.math.abs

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
    val onPlayNextInSeries: () -> Unit = {},
    val onRepeatChapter: (Boolean) -> Unit = {},
    val onOpenBook: (Long) -> Unit = {},
    val sleep: SleepTimerActions = SleepTimerActions(),
    val onSkipSilence: (Boolean) -> Unit = {},
    val onVoiceBoost: (Boolean) -> Unit = {},
    val onShowText: (Boolean) -> Unit = {},
    val onTextRetry: () -> Unit = {},
    val onTextDownload: (String) -> Unit = {},
)

/** Light-on-tint colours used everywhere on Now Playing (independent of light/dark theme). */
@Immutable
private data class StageColors(val content: Color, val muted: Color, val chip: Color, val track: Color, val playIcon: Color)

/**
 * Now Playing. Background: the cover blurred (Android 12+) under a gradient of its dominant
 * colour, so text and icons are always light-on-dark and readable in both themes.
 * The cover swipes left/right for next/previous chapter.
 */
@Composable
internal fun NowPlayingScreen(
    state: PlayerUiState,
    actions: NowPlayingActions,
    transcript: TranscriptUi = TranscriptUi(),
    modifier: Modifier = Modifier,
    coverModifier: Modifier = Modifier,
) {
    val now = state.nowPlaying
    val haptics = ChapterTheme.haptics
    val cover = rememberCoverColors(now?.coverUri, now?.bookTitle.orEmpty())
    val stage = StageColors(
        content = Color.White,
        muted = Color.White.copy(alpha = 0.72f),
        chip = Color.White.copy(alpha = 0.16f),
        track = Color.White.copy(alpha = 0.28f),
        playIcon = lerp(cover.dominant, Color.Black, 0.35f),
    )
    var showChapters by rememberSaveable { mutableStateOf(false) }
    var showSpeed by rememberSaveable { mutableStateOf(false) }
    var showBookmarkNote by rememberSaveable { mutableStateOf(false) }
    var showSleep by rememberSaveable { mutableStateOf(false) }
    var showCarMode by rememberSaveable { mutableStateOf(false) }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        StageBackground(now?.coverUri, cover.dominant)
        CompositionLocalProvider(LocalContentColor provides stage.content) {
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TopBar(state, stage, actions, textVisible = transcript.visible, onCarMode = { showCarMode = true })
                Spacer(Modifier.height(8.dp))
                // The cover takes whatever height is left, so large fonts and short screens
                // shrink it instead of pushing the controls off-screen.
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (transcript.visible) {
                        TranscriptPanel(
                            transcript = transcript,
                            positionMs = now?.globalPositionMs ?: 0,
                            onSeek = { actions.onSeek(it) },
                            onDownloadLanguage = actions.onTextDownload,
                            onRetry = actions.onTextRetry,
                        )
                    } else {
                        val side = minOf(maxWidth * COVER_WIDTH_FRACTION, maxHeight)
                        SwipeableCover(state, actions, coverModifier.size(side))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Titles(state, stage)
                Spacer(Modifier.height(16.dp))
                now?.problem?.let { problem ->
                    Text(stringResource(problem.messageRes), style = ChapterTheme.typography.body, color = stage.content, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    PillButton(stringResource(R.string.player_try_again), actions.onPlayPause)
                    Spacer(Modifier.height(16.dp))
                }
                if (now?.isEnded == true) {
                    Text(stringResource(R.string.player_finished), style = ChapterTheme.typography.body, color = stage.muted)
                    Spacer(Modifier.height(8.dp))
                    PillButton(stringResource(R.string.player_start_again), actions.onRestart)
                    state.nextInSeries?.let { next ->
                        Spacer(Modifier.height(12.dp))
                        Text(
                            stringResource(R.string.player_next_in_series, next.title),
                            style = ChapterTheme.typography.body,
                            color = stage.content,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                        Spacer(Modifier.height(8.dp))
                        PillButton(stringResource(R.string.player_play_next_in_series), actions.onPlayNextInSeries)
                    }
                    Spacer(Modifier.height(16.dp))
                }
                // Media playback controls and the seek bar are never mirrored (Material bidi rules).
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ProgressSection(state, stage, actions.onSeek)
                        Spacer(Modifier.height(8.dp))
                        TransportRow(state, stage = stage, actions = actions)
                    }
                }
                Spacer(Modifier.height(12.dp))
                SecondaryRow(
                    speed = now?.speed ?: 1f,
                    sleepLabel = sleepChipLabel(state.sleepTimer),
                    stage = stage,
                    onSpeed = { showSpeed = true },
                    onSleep = { showSleep = true },
                    onBookmark = { haptics.confirm(); actions.onAddBookmark(null) },
                    onBookmarkWithNote = { haptics.longPress(); showBookmarkNote = true },
                    onChapters = { showChapters = true },
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showCarMode) CarModeScreen(state, actions, onExit = { showCarMode = false })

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
    if (showSleep) {
        SleepTimerSheet(state.sleepTimer, state.sleepDefaultMinutes, actions.sleep, onDismiss = { showSleep = false })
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

@Composable
private fun StageBackground(coverUri: String?, dominant: Color) {
    if (coverUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        CoverBackdrop(coverUri, Modifier.fillMaxSize().blur(72.dp))
    }
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to lerp(dominant, Color.Black, 0.15f).copy(alpha = 0.82f),
                0.55f to lerp(dominant, Color.Black, 0.55f).copy(alpha = 0.92f),
                1f to Color.Black.copy(alpha = 0.96f),
            ),
        ),
    )
}

@Composable
private fun TopBar(state: PlayerUiState, stage: StageColors, actions: NowPlayingActions, textVisible: Boolean, onCarMode: () -> Unit) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = actions.onCollapse) {
            ChapterIconImage(ChapterIcons.ExpandMore, contentDescription = stringResource(R.string.player_collapse))
        }
        Spacer(Modifier.weight(1f))
        Text(stringResource(R.string.player_now_playing), style = ChapterTheme.typography.label, color = stage.muted)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = { OutputSwitcher.show(context) }) {
            ChapterIconImage(ChapterIcons.Devices, contentDescription = stringResource(R.string.cd_output_switcher))
        }
        Box {
            IconButton(onClick = { menu = true }) {
                ChapterIconImage(ChapterIcons.MoreVert, contentDescription = stringResource(R.string.cd_player_menu))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = ChapterTheme.shapes.menu, containerColor = ChapterTheme.colors.sheet) {
                val repeat = state.nowPlaying?.repeatChapter == true
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.player_repeat_chapter), style = ChapterTheme.typography.body, color = ChapterTheme.colors.onSurface) },
                    trailingIcon = { if (repeat) ChapterIconImage(ChapterIcons.Check, contentDescription = null, tint = ChapterTheme.colors.accentText) },
                    onClick = { menu = false; actions.onRepeatChapter(!repeat) },
                )
                CheckItem(stringResource(R.string.player_show_text), textVisible) { menu = false; actions.onShowText(!textVisible) }
                CheckItem(stringResource(R.string.player_skip_silence), state.skipSilence) { menu = false; actions.onSkipSilence(!state.skipSilence) }
                CheckItem(stringResource(R.string.player_voice_boost), state.voiceBoostDb > 0) { menu = false; actions.onVoiceBoost(state.voiceBoostDb == 0) }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.player_car_mode), style = ChapterTheme.typography.body, color = ChapterTheme.colors.onSurface) },
                    onClick = { menu = false; onCarMode() },
                )
                state.nowPlaying?.bookId?.let { id ->
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.player_go_to_book), style = ChapterTheme.typography.body, color = ChapterTheme.colors.onSurface) },
                        onClick = { menu = false; actions.onOpenBook(id) },
                    )
                }
            }
        }
    }
}

private const val COVER_WIDTH_FRACTION = 0.82f

/** Cover: swipe left → next chapter, swipe right → previous chapter. */
@Composable
private fun SwipeableCover(state: PlayerUiState, actions: NowPlayingActions, modifier: Modifier = Modifier) {
    val now = state.nowPlaying
    val thresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val next by rememberUpdatedState(actions.onNextChapter)
    val previous by rememberUpdatedState(actions.onPreviousChapter)
    var dragX by remember { mutableFloatStateOf(0f) }
    BookCover(
        coverUri = now?.coverUri,
        title = now?.bookTitle.orEmpty(),
        modifier = modifier
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragX = 0f },
                    onHorizontalDrag = { change, amount -> dragX += amount; change.consume() },
                    onDragEnd = {
                        when {
                            dragX < -thresholdPx -> next()
                            dragX > thresholdPx -> previous()
                        }
                        dragX = 0f
                    },
                )
            },
        shape = ChapterTheme.shapes.artworkHero,
    )
}

@Composable
private fun Titles(state: PlayerUiState, stage: StageColors) {
    val now = state.nowPlaying
    Text(
        now?.bookTitle ?: stringResource(R.string.player_nothing_playing),
        style = ChapterTheme.typography.displayTitle, color = stage.content,
        maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
    )
    now?.author?.let { Text(it, style = ChapterTheme.typography.listSubtitle, color = stage.muted, maxLines = 1) }
    val chapter = state.currentChapter
    val title = chapter?.title ?: now?.chapterTitle ?: return
    val count = state.chapters.size.takeIf { it > 0 } ?: now?.chapterCount ?: 0
    val number = (if (chapter != null) state.currentChapterIndex else now?.chapterIndex ?: 0) + 1
    val minutesLeft = ((state.chapterDurationMs - state.chapterPositionMs).coerceAtLeast(0) / 60_000).toInt()
    // TalkBack: "Chapter 4 of 23, 12 minutes left"
    val spoken = stringResource(R.string.player_chapter_of, number, count) + ", " +
        pluralStringResource(R.plurals.player_minutes_left, minutesLeft, minutesLeft)
    Text(
        title,
        style = ChapterTheme.typography.label,
        color = stage.content,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 6.dp).semantics { contentDescription = "$title, $spoken" },
    )
}

/** Slider + time labels. Tap the labels to switch chapter ↔ whole-book progress. Remaining time accounts for speed. */
@Composable
private fun ProgressSection(state: PlayerUiState, stage: StageColors, onSeek: (Long) -> Unit) {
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
        colors = SliderDefaults.colors(thumbColor = stage.content, activeTrackColor = stage.content, inactiveTrackColor = stage.track),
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
        Text(formatClock(shownMs), style = ChapterTheme.typography.time, color = stage.muted)
        Spacer(Modifier.weight(1f))
        Text(stringResource(if (bookMode) R.string.player_mode_book else R.string.player_mode_chapter), style = ChapterTheme.typography.caption, color = stage.content)
        Spacer(Modifier.weight(1f))
        Text(
            stringResource(R.string.player_time_remaining, formatClock(Speed.remainingAtSpeed(length - shownMs, speed))),
            style = ChapterTheme.typography.time, color = stage.muted,
        )
    }
}

@Composable
private fun TransportRow(state: PlayerUiState, stage: StageColors, actions: NowPlayingActions) {
    val isPlaying = state.nowPlaying?.isPlaying == true
    val backSeconds = (state.skipBackMs / 1_000).toInt()
    val forwardSeconds = (state.skipForwardMs / 1_000).toInt()
    val haptics = ChapterTheme.haptics
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        TransportButton(ChapterIcons.SkipPrevious, stringResource(R.string.player_previous_chapter), { haptics.skip(); actions.onPreviousChapter() })
        TransportButton(skipBackIcon(backSeconds), pluralStringResource(R.plurals.player_rewind_seconds, backSeconds, backSeconds), { haptics.skip(); actions.onSkipBack() })
        FilledIconButton(
            onClick = { if (isPlaying) haptics.pause() else haptics.play(); actions.onPlayPause() },
            modifier = Modifier.size(76.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = stage.content, contentColor = stage.playIcon),
        ) {
            ChapterIconImage(
                if (isPlaying) ChapterIcons.Pause else ChapterIcons.Play,
                contentDescription = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
                modifier = Modifier.size(40.dp),
            )
        }
        TransportButton(skipForwardIcon(forwardSeconds), pluralStringResource(R.plurals.player_forward_seconds, forwardSeconds, forwardSeconds), { haptics.skip(); actions.onSkipForward() })
        TransportButton(ChapterIcons.SkipNext, stringResource(R.string.player_next_chapter), { haptics.skip(); actions.onNextChapter() })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SecondaryRow(
    speed: Float,
    sleepLabel: String?,
    stage: StageColors,
    onSpeed: () -> Unit,
    onSleep: () -> Unit,
    onBookmark: () -> Unit,
    onBookmarkWithNote: () -> Unit,
    onChapters: () -> Unit,
) {
    val speedText = formatSpeed(speed)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        val speedLabel = stringResource(R.string.cd_speed, speedText)
        Surface(
            onClick = onSpeed,
            shape = ChapterTheme.shapes.pill,
            color = stage.chip,
            contentColor = stage.content,
            modifier = Modifier.sizeIn(minHeight = 48.dp, minWidth = 72.dp).semantics { contentDescription = speedLabel },
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(stringResource(R.string.player_speed_value, speedText), style = ChapterTheme.typography.time.copy(textDirection = TextDirection.Ltr))
            }
        }
        SleepChip(sleepLabel, stage, onSleep)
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
private fun CheckItem(label: String, checked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, style = ChapterTheme.typography.body, color = ChapterTheme.colors.onSurface) },
        trailingIcon = { if (checked) ChapterIconImage(ChapterIcons.Check, contentDescription = null, tint = ChapterTheme.colors.accentText) },
        onClick = onClick,
        modifier = Modifier.semantics { toggleableState = ToggleableState(checked) },
    )
}

/** Timer icon when off; the remaining time (or "End of chapter") in a chip when running. */
@Composable
private fun SleepChip(label: String?, stage: StageColors, onClick: () -> Unit) {
    val description = if (label == null) stringResource(R.string.cd_sleep_timer_off) else stringResource(R.string.cd_sleep_timer_on, label)
    Surface(
        onClick = onClick,
        shape = ChapterTheme.shapes.pill,
        color = if (label == null) Color.Transparent else stage.chip,
        contentColor = stage.content,
        modifier = Modifier.sizeIn(minHeight = 48.dp, minWidth = 48.dp).semantics { contentDescription = description },
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ChapterIconImage(ChapterIcons.Bedtime, contentDescription = null, modifier = Modifier.size(22.dp))
            if (label != null) Text(label, style = ChapterTheme.typography.time)
        }
    }
}

internal fun skipBackIcon(seconds: Int): ChapterIcon = when (seconds) {
    10 -> ChapterIcons.Replay10
    30 -> ChapterIcons.Replay30
    else -> ChapterIcons.Replay
}

internal fun skipForwardIcon(seconds: Int): ChapterIcon = when (seconds) {
    10 -> ChapterIcons.Forward10
    30 -> ChapterIcons.Forward30
    else -> ChapterIcons.Forward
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

/** Plain-language explanation of a playback failure. */
internal val PlaybackProblem.messageRes: Int
    get() = when (this) {
        PlaybackProblem.FILE_MISSING -> R.string.player_problem_missing
        PlaybackProblem.NO_ACCESS -> R.string.player_problem_access
        PlaybackProblem.UNSUPPORTED -> R.string.player_problem_unsupported
        PlaybackProblem.NETWORK -> R.string.player_problem_network
        PlaybackProblem.OTHER -> R.string.player_problem_other
    }

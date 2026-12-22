package com.audio.nplayer.feature.player

import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.component.CoverBackdrop
import com.audio.nplayer.core.designsystem.component.PillButton
import com.audio.nplayer.core.designsystem.component.RatingStars
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.component.formatDuration
import com.audio.nplayer.core.designsystem.component.rememberCoverColors
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterStageTheme
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.designsystem.theme.StageColors
import com.audio.nplayer.core.designsystem.theme.StageDefaults
import com.audio.nplayer.core.designsystem.theme.stageColors
import com.audio.nplayer.core.media.logic.Speed
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.PlaybackProblem
import com.audio.nplayer.core.model.SleepStop
import com.audio.nplayer.core.model.SleepTimerState
import com.audio.nplayer.core.model.SpeedScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs
import kotlin.math.ceil

/** User actions from Now Playing and its sheets. */
internal class NowPlayingActions(
    val onCollapse: () -> Unit = {},
    val onPlayPause: () -> Unit = {},
    val onSkipBack: () -> Unit = {},
    val onSkipForward: () -> Unit = {},
    /** Long-press on a skip button: ± 2 minutes. */
    val onSeekBy: (Long) -> Unit = {},
    val onNextChapter: () -> Unit = {},
    val onPreviousChapter: () -> Unit = {},
    val onSeek: (Long) -> Unit = {},
    val onChapter: (Chapter) -> Unit = {},
    val onBookmark: (Bookmark) -> Unit = {},
    val onSpeed: (Float, SpeedScope) -> Unit = { _, _ -> },
    /** The speed popover's scope choice, remembered for next time (true = all books). */
    val onSpeedScope: (Boolean) -> Unit = {},
    val onAddBookmark: (String?) -> Unit = {},
    val onEditBookmark: (Bookmark, String, String) -> Unit = { _, _, _ -> },
    val onDeleteBookmark: (Bookmark) -> Unit = {},
    val onRestart: () -> Unit = {},
    val onPlayNextInSeries: () -> Unit = {},
    val onRepeatChapter: (Boolean) -> Unit = {},
    val onOpenBook: (Long) -> Unit = {},
    val sleep: SleepTimerActions = SleepTimerActions(),
    /** Undo after a long-press turned the sleep timer off: minutes left, 0 = end of chapter. */
    val onRestoreSleep: (Int) -> Unit = {},
    val sound: SoundActions = SoundActions(),
    val onShowText: (Boolean) -> Unit = {},
    val onTextRetry: () -> Unit = {},
    val onTextDownload: (String) -> Unit = {},
    /** Finished screen: 1–5, null clears the rating; an empty note removes it. */
    val onRate: (Int?) -> Unit = {},
    val onReviewNote: (String) -> Unit = {},
)

private enum class PlayerSheet { None, Chapters, Bookmarks, Sleep, Sound, Note, ReviewNote, History }

/** Below this cover size the cover becomes a 96 dp thumbnail beside the titles. */
private val COMPACT_BELOW = 120.dp
private val COVER_MAX = 312.dp
private val COMPACT_COVER = 96.dp
private const val COVER_WIDTH_FRACTION = 0.82f

/** A second Bookmark tap within this time and distance edits the first bookmark instead. */
private const val DUPLICATE_GUARD_MS = 10_000L

/**
 * Now Playing (redesign Appendix 2 §2, A5.8). Laid out from the bottom up: action dock,
 * transport, time row, chapter slider, book strip, titles; the cover takes what is left, so
 * extra height becomes space above the cover and small screens or large fonts shrink the cover
 * (then a compact row) instead of pushing controls off-screen. The stage is always dark.
 */
@Composable
internal fun NowPlayingScreen(
    state: PlayerUiState,
    actions: NowPlayingActions,
    transcript: TranscriptUi = TranscriptUi(),
    modifier: Modifier = Modifier,
    coverModifier: Modifier = Modifier,
    pill: StagePillState = rememberStagePillState(),
) {
    val now = state.nowPlaying
    val latest by rememberUpdatedState(state)
    val haptics = ChapterTheme.haptics
    val resources = LocalResources.current
    val density = LocalDensity.current
    val cover = rememberCoverColors(now?.coverUri, now?.bookTitle.orEmpty())
    val stage = remember(cover.dominant, state.blackStage) { stageColors(cover.dominant, state.blackStage) }
    var sheet by rememberSaveable { mutableStateOf(PlayerSheet.None) }
    var showSpeed by rememberSaveable { mutableStateOf(false) }
    var showCarMode by rememberSaveable { mutableStateOf(false) }
    var noteTarget by rememberSaveable { mutableStateOf<Long?>(null) }
    var dragSpeed by remember { mutableStateOf<Float?>(null) }
    var dragPositionMs by remember { mutableStateOf<Long?>(null) }
    var bookmarkFilled by remember { mutableStateOf(false) }
    var dockTopPx by remember { mutableFloatStateOf(0f) }
    var coverZonePx by remember { mutableIntStateOf(Int.MAX_VALUE) }
    // [elapsed time, global position] of the last Bookmark tap, for the duplicate guard.
    val lastBookmark = remember { longArrayOf(-DUPLICATE_GUARD_MS, -1L) }
    val largeFont = density.fontScale >= 1.5f
    val hasChapters = state.chapters.size > 1
    val compact = !transcript.visible && with(density) { coverZonePx.toDp() } < COMPACT_BELOW

    val promptMs = rememberPromptRemaining(state.sleepTimer)
    // Tight layouts have no free cover to put the prompt on, so it takes the titles' place for that minute.
    // Decided once when it appears: swapping them changes the cover zone and would flip the choice back.
    val promptReplacesTitles = remember(promptMs != null) { compact || largeFont }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun shareFinish(card: FinishCard) {
        scope.launch {
            try {
                FinishShare.share(context, card, resources.getString(R.string.finish_share))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                pill.show(resources.getString(R.string.finish_share_failed), durationMs = StagePillState.NOTICE_MS)
            }
        }
    }

    LaunchedEffect(bookmarkFilled) { if (bookmarkFilled) { delay(1_200); bookmarkFilled = false } }

    fun nearestBookmark(positionMs: Long): Bookmark? =
        latest.bookmarks.minByOrNull { abs(it.globalPositionMs - positionMs) }?.takeIf { abs(it.globalPositionMs - positionMs) < 5_000 }

    fun addBookmark() {
        val position = latest.nowPlaying?.globalPositionMs ?: return
        val t = SystemClock.elapsedRealtime()
        if (t - lastBookmark[0] < DUPLICATE_GUARD_MS && abs(position - lastBookmark[1]) < DUPLICATE_GUARD_MS) {
            noteTarget = nearestBookmark(lastBookmark[1])?.id
            sheet = PlayerSheet.Note
            return
        }
        haptics.confirm()
        actions.onAddBookmark(null)
        lastBookmark[0] = t
        lastBookmark[1] = position
        bookmarkFilled = true
        pill.show(
            resources.getString(R.string.pill_bookmark_added, formatClock(position)),
            resources.getString(R.string.pill_add_note),
        ) {
            noteTarget = nearestBookmark(position)?.id
            sheet = PlayerSheet.Note
        }
    }

    fun toggleSpeed() {
        haptics.longPress()
        val speed = latest.nowPlaying?.speed ?: 1f
        val target = if (abs(speed - 1f) > 0.001f) 1f else latest.lastCustomSpeed
        actions.onSpeed(target, SpeedScope.THIS_BOOK)
        pill.show(resources.getString(R.string.pill_speed, formatSpeed(target)), durationMs = StagePillState.NOTICE_MS)
    }

    fun sleepLongPress() {
        haptics.longPress()
        when (val timer = latest.sleepTimer) {
            SleepTimerState.Off -> {
                actions.sleep.onMinutes(latest.sleepDefaultMinutes)
                pill.show(resources.getString(R.string.pill_sleep_started, latest.sleepDefaultMinutes), durationMs = StagePillState.NOTICE_MS)
            }
            else -> {
                val minutesLeft = (timer as? SleepTimerState.Countdown)
                    ?.let { ceil(it.remainingAt(SystemClock.elapsedRealtime()) / 60_000.0).toInt().coerceAtLeast(1) } ?: 0
                actions.sleep.onCancel()
                pill.show(resources.getString(R.string.pill_sleep_off), resources.getString(R.string.player_undo)) { actions.onRestoreSleep(minutesLeft) }
            }
        }
    }

    fun toggleSkipSilence() {
        haptics.longPress()
        val on = !latest.skipSilence
        actions.sound.onSkipSilence(on)
        pill.show(resources.getString(if (on) R.string.pill_skip_silence_on else R.string.pill_skip_silence_off), durationMs = StagePillState.NOTICE_MS)
    }

    fun previousChapter() {
        if (latest.currentChapter != null && latest.chapterPositionMs > 3_000) {
            pill.show(resources.getString(R.string.player_back_to_chapter_start), durationMs = StagePillState.NOTICE_MS)
        }
        actions.onPreviousChapter()
    }

    Box(modifier.fillMaxSize().background(Color.Black)) {
        StageBackground(now?.coverUri, stage)
        CompositionLocalProvider(LocalContentColor provides stage.content) {
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                val narrow = maxWidth < 340.dp
                val boxHeightPx = constraints.maxHeight.toFloat()
                Column(Modifier.fillMaxSize()) {
                    TopBar(
                        state = state,
                        stage = stage,
                        textVisible = transcript.visible,
                        onCollapse = actions.onCollapse,
                        onRepeatChapter = actions.onRepeatChapter,
                        onShowText = actions.onShowText,
                        onCarMode = { showCarMode = true },
                        onOpenBook = actions.onOpenBook,
                        onHistory = { sheet = PlayerSheet.History },
                    )
                    // Cover zone: whatever height is left. The cover sits at its bottom, so spare
                    // height on tall phones becomes space at the top, never between controls.
                    BoxWithConstraints(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onSizeChanged { coverZonePx = it.height }
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        when {
                            transcript.visible -> TranscriptPanel(
                                transcript = transcript,
                                positionMs = now?.globalPositionMs ?: 0,
                                onSeek = { actions.onSeek(it) },
                                onDownloadLanguage = actions.onTextDownload,
                                onRetry = actions.onTextRetry,
                            )
                            now?.isEnded == true -> FinishedBlock(state, stage, actions, onNote = { sheet = PlayerSheet.ReviewNote }, onShare = ::shareFinish)
                            else -> {
                                val side = minOf(maxWidth * COVER_WIDTH_FRACTION, maxHeight, COVER_MAX)
                                if (side >= COMPACT_BELOW) {
                                    SwipeableCover(state, actions, coverModifier.size(side))
                                }
                            }
                        }
                        if (promptMs != null && !promptReplacesTitles) {
                            StillListeningPrompt(promptMs, stage, actions.sleep.onAddMinutes, Modifier.padding(bottom = 8.dp))
                        }
                    }
                    Spacer(Modifier.height(if (largeFont) 8.dp else 16.dp))
                    if (promptMs != null && promptReplacesTitles) {
                        StillListeningPrompt(promptMs, stage, actions.sleep.onAddMinutes, Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 16.dp))
                    } else {
                        TitleBlock(
                            state = state,
                            stage = stage,
                            largeFont = largeFont,
                            onOpenBook = now?.bookId?.let { id -> { actions.onOpenBook(id) } },
                            leading = if (compact && now?.isEnded != true) {
                                { SwipeableCover(state, actions, coverModifier.size(COMPACT_COVER)) }
                            } else {
                                null
                            },
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    }
                    Spacer(Modifier.height(if (largeFont) 8.dp else 16.dp))
                    // Media transport, seek bar and book strip are never mirrored (Material bidi rules).
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Column {
                            val chapterStart = if (hasChapters) state.currentChapter?.globalStartMs ?: 0 else 0
                            val length = (if (hasChapters) state.chapterDurationMs else now?.totalDurationMs ?: 0).coerceAtLeast(1)
                            val position = ((now?.globalPositionMs ?: 0) - chapterStart).coerceIn(0, length)
                            BookStrip(
                                state = state,
                                stage = stage,
                                onOpenChapters = { sheet = if (hasChapters) PlayerSheet.Chapters else PlayerSheet.Bookmarks },
                                modifier = Modifier.padding(horizontal = 24.dp),
                            )
                            ChapterSlider(
                                positionMs = position,
                                lengthMs = length,
                                enabled = now != null && now.problem == null,
                                stage = stage,
                                onSeek = { actions.onSeek(chapterStart + it) },
                                onDrag = { dragPositionMs = it },
                                accessibilityActions = sliderActions(state, actions, ::previousChapter),
                                modifier = Modifier.padding(horizontal = 24.dp),
                            )
                            val problem = now?.problem
                            if (problem != null) {
                                ProblemBlock(problem, stage, actions.onPlayPause, Modifier.padding(horizontal = 24.dp))
                            } else {
                                TimeRow(dragPositionMs ?: position, length, now?.speed ?: 1f, stage, Modifier.padding(horizontal = 24.dp))
                            }
                            Spacer(Modifier.height(if (largeFont) 4.dp else 12.dp))
                            TransportRow(
                                state = state,
                                stage = stage,
                                actions = actions,
                                sizes = if (narrow) TransportSizes.Narrow else TransportSizes.Normal,
                                onPreviousChapter = ::previousChapter,
                                modifier = Modifier.padding(horizontal = 8.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(if (largeFont) 4.dp else 12.dp))
                    Dock(
                        state = state,
                        stage = stage,
                        largeFont = largeFont,
                        hasChapters = hasChapters,
                        bookmarkFilled = bookmarkFilled,
                        onSpeed = { showSpeed = true },
                        onSpeedLong = ::toggleSpeed,
                        onSpeedPreview = { dragSpeed = it },
                        onSpeedCommit = { actions.onSpeed(it, SpeedScope.THIS_BOOK) },
                        onSleep = { sheet = PlayerSheet.Sleep },
                        onSleepLong = ::sleepLongPress,
                        onBookmark = ::addBookmark,
                        onBookmarkLong = { haptics.longPress(); noteTarget = null; sheet = PlayerSheet.Note },
                        onChapters = { sheet = if (hasChapters) PlayerSheet.Chapters else PlayerSheet.Bookmarks },
                        onChaptersLong = { haptics.longPress(); sheet = PlayerSheet.Bookmarks },
                        onSound = { sheet = PlayerSheet.Sound },
                        onSoundLong = ::toggleSkipSilence,
                        modifier = Modifier
                            .padding(horizontal = 8.dp)
                            .onGloballyPositioned { dockTopPx = it.positionInParent().y },
                    )
                    Spacer(Modifier.height(8.dp))
                }

                val aboveDock: Dp = with(density) { (boxHeightPx - dockTopPx).coerceAtLeast(0f).toDp() } + 8.dp
                StagePillHost(pill, stage, Modifier.align(Alignment.BottomCenter).padding(bottom = aboveDock, start = 16.dp, end = 16.dp))
                dragSpeed?.let { speed ->
                    Surface(
                        shape = ChapterTheme.shapes.pill,
                        color = stage.pill,
                        contentColor = stage.onPill,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = aboveDock),
                    ) {
                        Text(
                            stringResource(R.string.player_speed_value, formatSpeed(speed)),
                            style = ChapterTheme.typography.displayNumeric.copy(fontSize = 28.sp, lineHeight = 34.sp),
                            color = stage.onPill,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                }
                if (showSpeed) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showSpeed = false },
                    )
                    ChapterStageTheme {
                        SpeedPopover(
                            current = now?.speed ?: 1f,
                            initialAllBooks = state.speedAllBooks,
                            onSpeed = { speed, scope -> actions.onSpeed(speed, scope) },
                            onScope = actions.onSpeedScope,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = aboveDock, start = 12.dp, end = 12.dp)
                                .widthIn(max = 420.dp),
                        )
                    }
                }
            }
        }
    }

    BackHandler(enabled = showSpeed) { showSpeed = false }

    if (showCarMode) CarModeScreen(state, actions, onExit = { showCarMode = false })

    // Sheets opened from the stage always use the dark palette (A4 #11).
    ChapterStageTheme {
        when (sheet) {
            PlayerSheet.None -> Unit
            PlayerSheet.Chapters, PlayerSheet.Bookmarks -> ChaptersSheet(
                state = state,
                startOnBookmarks = sheet == PlayerSheet.Bookmarks,
                onDismiss = { sheet = PlayerSheet.None },
                onChapter = { actions.onChapter(it); sheet = PlayerSheet.None },
                onBookmark = { actions.onBookmark(it); sheet = PlayerSheet.None },
                onEditBookmark = actions.onEditBookmark,
                onDeleteBookmark = actions.onDeleteBookmark,
            )
            PlayerSheet.Sleep -> SleepTimerSheet(state.sleepTimer, state.sleepDefaultMinutes, actions.sleep, onDismiss = { sheet = PlayerSheet.None })
            PlayerSheet.Sound -> SoundSheet(state, actions.sound, onDismiss = { sheet = PlayerSheet.None })
            PlayerSheet.History -> {
                // The place playing now isn't worth a row; fixed when the sheet opens.
                val points = remember(state.history) {
                    val here = latest.nowPlaying?.globalPositionMs ?: 0
                    state.history.filter { abs(it.positionMs - here) >= SleepStop.SAME_SPOT_MS }
                }
                PositionHistorySheet(points, state.chapters, onDismiss = { sheet = PlayerSheet.None }, onSeek = { actions.onSeek(it); sheet = PlayerSheet.None })
            }
            PlayerSheet.ReviewNote -> BookmarkNoteSheet(
                hint = stringResource(R.string.finish_note_hint, now?.bookTitle.orEmpty()),
                initialNote = state.reviewNote,
                onDismiss = { sheet = PlayerSheet.None },
                onSave = { actions.onReviewNote(it); sheet = PlayerSheet.None },
            )
            PlayerSheet.Note -> {
                val target = state.bookmarks.firstOrNull { it.id == noteTarget }
                val positionMs = target?.globalPositionMs ?: now?.globalPositionMs ?: 0
                val chapterLabel = state.currentChapter?.title ?: now?.bookTitle.orEmpty()
                BookmarkNoteSheet(
                    hint = stringResource(R.string.player_book_author, chapterLabel, formatClock(positionMs)),
                    initialNote = target?.note,
                    onDismiss = { sheet = PlayerSheet.None },
                    onSave = { note ->
                        if (target != null) actions.onEditBookmark(target, target.title.orEmpty(), note) else actions.onAddBookmark(note.ifBlank { null })
                        sheet = PlayerSheet.None
                    },
                )
            }
        }
    }
}

/** Slider custom actions: skip and chapter jumps without dragging (Appendix 2 §15). */
@Composable
private fun sliderActions(state: PlayerUiState, actions: NowPlayingActions, previousChapter: () -> Unit): List<CustomAccessibilityAction> {
    val back = (state.skipBackMs / 1_000).toInt()
    val forward = (state.skipForwardMs / 1_000).toInt()
    val backLabel = pluralStringResource(R.plurals.player_rewind_seconds, back, back)
    val forwardLabel = pluralStringResource(R.plurals.player_forward_seconds, forward, forward)
    val previous = stringResource(R.string.player_previous_chapter)
    val next = stringResource(R.string.player_next_chapter)
    return remember(backLabel, forwardLabel, previous, next, actions) {
        listOf(
            CustomAccessibilityAction(backLabel) { actions.onSkipBack(); true },
            CustomAccessibilityAction(forwardLabel) { actions.onSkipForward(); true },
            CustomAccessibilityAction(previous) { previousChapter(); true },
            CustomAccessibilityAction(next) { actions.onNextChapter(); true },
        )
    }
}

/**
 * Stage background (Appendix 3 §3.7): the blurred cover at 55 % under a gradient of absolute
 * tones of the cover's hue, plus a 20 % scrim behind the lower 55 %. Black stage: flat black
 * with a faint cover-colour glow behind the cover.
 */
@Composable
private fun StageBackground(coverUri: String?, stage: StageColors) {
    if (stage.isBlack) {
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(stage.glow, Color.Transparent))))
        return
    }
    Box(Modifier.fillMaxSize().background(stage.bottom))
    if (coverUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        CoverBackdrop(coverUri, Modifier.fillMaxSize().blur(72.dp).alpha(StageDefaults.BLUR_ALPHA))
    }
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to stage.top.copy(alpha = 0.86f),
                0.45f to stage.mid.copy(alpha = 0.90f),
                1f to stage.bottom.copy(alpha = 0.96f),
            ),
        ),
    )
    Column(Modifier.fillMaxSize()) {
        Spacer(Modifier.weight(0.45f))
        Box(Modifier.fillMaxWidth().weight(0.55f).background(stage.scrim))
    }
}

/** Collapse · state glyphs · audio output · ⋮ (rare actions only). */
@Composable
private fun TopBar(
    state: PlayerUiState,
    stage: StageColors,
    textVisible: Boolean,
    onCollapse: () -> Unit,
    onRepeatChapter: (Boolean) -> Unit,
    onShowText: (Boolean) -> Unit,
    onCarMode: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onHistory: () -> Unit,
) {
    val context = LocalContext.current
    val now = state.nowPlaying
    var menu by remember { mutableStateOf(false) }
    val repeat = now?.repeatChapter == true
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onCollapse) {
            ChapterIconImage(ChapterIcons.ExpandMore, contentDescription = stringResource(R.string.player_collapse))
        }
        Spacer(Modifier.weight(1f))
        if (repeat) {
            ChapterIconImage(ChapterIcons.Repeat, contentDescription = stringResource(R.string.cd_repeat_chapter_on), tint = stage.muted, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = { OutputSwitcher.show(context) }) {
            ChapterIconImage(ChapterIcons.Devices, contentDescription = stringResource(R.string.cd_output_switcher))
        }
        Box {
            IconButton(onClick = { menu = true }) {
                ChapterIconImage(ChapterIcons.MoreVert, contentDescription = stringResource(R.string.cd_player_menu))
            }
            ChapterStageTheme {
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = ChapterTheme.shapes.menu, containerColor = ChapterTheme.colors.sheet) {
                    CheckItem(stringResource(R.string.player_show_text), textVisible) { menu = false; onShowText(!textVisible) }
                    CheckItem(stringResource(R.string.player_repeat_chapter), repeat) { menu = false; onRepeatChapter(!repeat) }
                    MenuItem(stringResource(R.string.player_position_history)) { menu = false; onHistory() }
                    MenuItem(stringResource(R.string.player_car_mode)) { menu = false; onCarMode() }
                    now?.bookId?.let { id -> MenuItem(stringResource(R.string.player_go_to_book)) { menu = false; onOpenBook(id) } }
                    if (now != null) {
                        val text = stringResource(R.string.player_share_text, now.bookTitle, formatClock(now.globalPositionMs))
                        val chooserTitle = stringResource(R.string.player_share_position)
                        MenuItem(chooserTitle) {
                            menu = false
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                            context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, style = ChapterTheme.typography.body, color = ChapterTheme.colors.onSurface) },
        onClick = onClick,
    )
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

/**
 * Chapter title first (A4 #22): `displayTitle` with step-based auto-size, then "Book · Author"
 * (tap = go to book). Books without chapters: book title, then author. [leading] is the compact
 * cover on short screens.
 */
@Composable
private fun TitleBlock(
    state: PlayerUiState,
    stage: StageColors,
    largeFont: Boolean,
    onOpenBook: (() -> Unit)?,
    leading: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val now = state.nowPlaying
    val hasChapters = state.chapters.size > 1 || (state.chapters.isEmpty() && (now?.chapterCount ?: 0) > 1)
    val number = (if (state.currentChapter != null) state.currentChapterIndex else now?.chapterIndex ?: 0) + 1
    val count = state.chapters.size.takeIf { it > 0 } ?: now?.chapterCount ?: 0
    val chapterTitle = state.currentChapter?.title ?: now?.chapterTitle ?: stringResource(R.string.player_chapter_fallback, number)
    val primary = when {
        now == null -> stringResource(R.string.player_nothing_playing)
        hasChapters -> chapterTitle
        else -> now.bookTitle
    }
    val secondary = when {
        now == null -> null
        hasChapters -> now.author?.let { stringResource(R.string.player_book_author, now.bookTitle, it) } ?: now.bookTitle
        else -> now.author
    }
    val minutesLeft = ((state.chapterDurationMs - state.chapterPositionMs).coerceAtLeast(0) / 60_000).toInt()
    // TalkBack: "The Storm, Chapter 3 of 4, 12 minutes left"
    val spoken = if (hasChapters) {
        "$primary, " + stringResource(R.string.player_chapter_of, number, count) + ", " +
            pluralStringResource(R.plurals.player_minutes_left, minutesLeft, minutesLeft)
    } else {
        primary
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            BasicText(
                text = primary,
                style = ChapterTheme.typography.displayTitle.copy(color = stage.content, textAlign = TextAlign.Start),
                maxLines = if (largeFont || leading != null) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 17.sp, maxFontSize = 24.sp, stepSize = 1.sp),
                modifier = Modifier.semantics { contentDescription = spoken },
            )
            if (secondary != null) {
                val goLabel = stringResource(R.string.cd_go_to_book, secondary)
                Text(
                    secondary,
                    style = ChapterTheme.typography.listSubtitle,
                    color = stage.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .then(if (onOpenBook != null) Modifier.clickable(onClick = onOpenBook).semantics { contentDescription = goLabel } else Modifier),
                )
            }
        }
    }
}

/** Error: message + Try again in place of the time row (the dock stays usable). */
@Composable
private fun ProblemBlock(problem: PlaybackProblem, stage: StageColors, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(problem.messageRes),
            style = ChapterTheme.typography.caption,
            color = stage.content,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        PillButton(stringResource(R.string.player_try_again), onRetry)
    }
}

/**
 * Finished: the cover zone shows what the book took, a rating, a note, Share, the next book and
 * Start again. Scrolls where they don't all fit.
 */
@Composable
private fun FinishedBlock(state: PlayerUiState, stage: StageColors, actions: NowPlayingActions, onNote: () -> Unit, onShare: (FinishCard) -> Unit) {
    val now = state.nowPlaying ?: return
    val finish = state.finish
    val spent = finish?.takeIf { it.listenedMs >= 60_000 }
        ?.let { pluralStringResource(R.plurals.finish_time_spent, it.days, it.days, formatDuration(it.listenedMs)) }
    val card = FinishCard(
        title = now.bookTitle,
        author = now.author,
        coverUri = now.coverUri,
        rating = state.rating,
        lines = listOfNotNull(finish?.let { stringResource(R.string.finish_date, formatDate(it.finishedAt)) }, spent),
        appName = stringResource(R.string.finish_card_app),
        background = stage.bottom.toArgb(),
    )
    Column(
        Modifier.fillMaxHeight().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.player_finished), style = ChapterTheme.typography.displayTitle, color = stage.content, textAlign = TextAlign.Center)
        spent?.let { Text(it, style = ChapterTheme.typography.body, color = stage.muted, textAlign = TextAlign.Center) }
        RatingStars(state.rating, actions.onRate, color = stage.accent, emptyColor = stage.muted)
        state.reviewNote?.let { Text(it, style = ChapterTheme.typography.body, color = stage.content, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StageTextButton(stringResource(if (state.reviewNote == null) R.string.pill_add_note else R.string.finish_edit_note), stage, onNote)
            StageTextButton(stringResource(R.string.finish_share), stage) { onShare(card) }
        }
        PillButton(stringResource(R.string.player_start_again), actions.onRestart)
        state.nextInSeries?.let { next ->
            Text(
                stringResource(R.string.player_next_in_series, next.title),
                style = ChapterTheme.typography.body,
                color = stage.muted,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            PillButton(stringResource(R.string.player_play_next_in_series), actions.onPlayNextInSeries)
        }
    }
}

@Composable
private fun StageTextButton(label: String, stage: StageColors, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(label, style = ChapterTheme.typography.labelLarge, color = stage.content)
    }
}

private fun formatDate(epochMs: Long): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))

/** Speed · Sleep · Bookmark · Chapters · Sound (Appendix 2 §3). */
@Composable
private fun Dock(
    state: PlayerUiState,
    stage: StageColors,
    largeFont: Boolean,
    hasChapters: Boolean,
    bookmarkFilled: Boolean,
    onSpeed: () -> Unit,
    onSpeedLong: () -> Unit,
    onSpeedPreview: (Float?) -> Unit,
    onSpeedCommit: (Float) -> Unit,
    onSleep: () -> Unit,
    onSleepLong: () -> Unit,
    onBookmark: () -> Unit,
    onBookmarkLong: () -> Unit,
    onChapters: () -> Unit,
    onChaptersLong: () -> Unit,
    onSound: () -> Unit,
    onSoundLong: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = state.nowPlaying
    val haptics = ChapterTheme.haptics
    val speed = now?.speed ?: 1f
    val currentSpeed by rememberUpdatedState(speed)
    val speedText = formatSpeed(speed)
    val customSpeed = abs(speed - 1f) > 0.001f
    val showLabel = !largeFont
    val toggleTarget = formatSpeed(if (customSpeed) 1f else state.lastCustomSpeed)

    val up = stringResource(R.string.cd_speed_up)
    val down = stringResource(R.string.cd_speed_down)
    val reset = stringResource(R.string.cd_speed_reset)
    val toggle = stringResource(R.string.cd_speed_toggle, toggleTarget)
    val speedActions = remember(speed, up, down, reset, toggle) {
        listOf(
            CustomAccessibilityAction(up) { onSpeedCommit(Speed.stepUp(speed)); true },
            CustomAccessibilityAction(down) { onSpeedCommit(Speed.stepDown(speed)); true },
            CustomAccessibilityAction(reset) { onSpeedCommit(1f); true },
        )
    }

    val sleepLabel = sleepChipLabel(state.sleepTimer)
    val sleepRemaining = rememberSleepRemaining(state.sleepTimer)
    val sleepValue = when (val timer = state.sleepTimer) {
        SleepTimerState.Off -> null
        SleepTimerState.EndOfChapter -> stringResource(R.string.sleep_end_of_chapter_short)
        is SleepTimerState.Countdown -> {
            val ms = sleepRemaining ?: timer.remainingMs
            if (ms >= 60_000) stringResource(R.string.sleep_minutes_short, ceil(ms / 60_000.0).toInt()) else formatClock(ms)
        }
    }
    val sleepProgress = when (val timer = state.sleepTimer) {
        is SleepTimerState.Countdown -> ((sleepRemaining ?: timer.remainingMs).toFloat() / timer.totalMs.coerceAtLeast(1)).coerceIn(0f, 1f)
        SleepTimerState.EndOfChapter -> 1f
        SleepTimerState.Off -> null
    }
    val sleepDescription = if (sleepLabel == null) stringResource(R.string.cd_sleep_timer_off) else stringResource(R.string.cd_sleep_timer_on, sleepLabel)
    val sleepActionLabel = if (state.sleepTimer == SleepTimerState.Off) {
        stringResource(R.string.cd_sleep_start_default, state.sleepDefaultMinutes)
    } else {
        stringResource(R.string.cd_sleep_turn_off)
    }

    val bookmarkNote = stringResource(R.string.cd_bookmark_with_note)
    val showBookmarks = stringResource(R.string.cd_show_bookmarks)
    val skipSilence = stringResource(R.string.cd_toggle_skip_silence)

    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        DockSlot(
            label = stringResource(R.string.dock_speed),
            value = stringResource(R.string.player_speed_value, speedText).takeIf { customSpeed },
            description = stringResource(R.string.cd_speed, speedText),
            stage = stage,
            showLabel = showLabel,
            onClick = onSpeed,
            onLongClick = onSpeedLong,
            longClickLabel = toggle,
            accessibilityActions = speedActions + CustomAccessibilityAction(toggle) { onSpeedLong(); true },
            modifier = Modifier.weight(1f).speedDrag(now != null, { currentSpeed }, haptics, onSpeedPreview, onSpeedCommit),
        ) { DockIcon(ChapterIcons.Speed) }
        DockSlot(
            label = stringResource(R.string.dock_sleep),
            value = sleepValue,
            description = sleepDescription,
            stage = stage,
            showLabel = showLabel,
            onClick = onSleep,
            onLongClick = onSleepLong,
            longClickLabel = sleepActionLabel,
            accessibilityActions = listOf(CustomAccessibilityAction(sleepActionLabel) { onSleepLong(); true }),
            modifier = Modifier.weight(1f),
        ) { SleepGlyph(ChapterIcons.Bedtime, sleepProgress, stage) }
        DockSlot(
            label = stringResource(R.string.dock_bookmark),
            value = null,
            description = stringResource(R.string.cd_add_bookmark),
            stage = stage,
            showLabel = showLabel,
            onClick = onBookmark,
            onLongClick = onBookmarkLong,
            longClickLabel = bookmarkNote,
            accessibilityActions = listOf(CustomAccessibilityAction(bookmarkNote) { onBookmarkLong(); true }),
            modifier = Modifier.weight(1f),
        ) { DockIcon(if (bookmarkFilled) ChapterIcons.BookmarkFilled else ChapterIcons.Bookmark) }
        DockSlot(
            label = stringResource(if (hasChapters) R.string.dock_chapters else R.string.dock_bookmarks),
            value = null,
            description = stringResource(R.string.cd_chapters),
            stage = stage,
            showLabel = showLabel,
            onClick = onChapters,
            onLongClick = onChaptersLong,
            longClickLabel = showBookmarks,
            accessibilityActions = listOf(CustomAccessibilityAction(showBookmarks) { onChaptersLong(); true }),
            modifier = Modifier.weight(1f),
        ) { DockIcon(if (hasChapters) ChapterIcons.QueueMusic else ChapterIcons.Bookmarks) }
        DockSlot(
            label = stringResource(R.string.dock_sound),
            value = null,
            description = stringResource(if (state.anySoundEffect) R.string.cd_sound_on else R.string.cd_sound),
            stage = stage,
            showLabel = showLabel,
            onClick = onSound,
            onLongClick = onSoundLong,
            longClickLabel = skipSilence,
            accessibilityActions = listOf(CustomAccessibilityAction(skipSilence) { onSoundLong(); true }),
            dot = state.anySoundEffect,
            modifier = Modifier.weight(1f),
        ) { DockIcon(ChapterIcons.GraphicEq) }
    }
}

/** "1.25", "1.5", "2" — no trailing zeros. */
internal fun formatSpeed(speed: Float): String =
    java.math.BigDecimal(Speed.normalize(speed).toDouble()).setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

internal fun skipBackIcon(seconds: Int): com.audio.nplayer.core.designsystem.icon.ChapterIcon = when (seconds) {
    10 -> ChapterIcons.Replay10
    30 -> ChapterIcons.Replay30
    else -> ChapterIcons.Replay
}

internal fun skipForwardIcon(seconds: Int): com.audio.nplayer.core.designsystem.icon.ChapterIcon = when (seconds) {
    10 -> ChapterIcons.Forward10
    30 -> ChapterIcons.Forward30
    else -> ChapterIcons.Forward
}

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

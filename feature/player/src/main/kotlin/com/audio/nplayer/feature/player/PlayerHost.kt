package com.audio.nplayer.feature.player

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.CoverTransition
import com.audio.nplayer.core.designsystem.component.LocalAppChrome
import com.audio.nplayer.core.designsystem.component.LocalCoverTransition
import com.audio.nplayer.core.designsystem.component.coverKey
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.component.sharedCover
import com.audio.nplayer.core.designsystem.theme.ChapterMotion
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Hosts the persistent mini player, the Now Playing overlay and the seek-undo snackbar above the
 * app's NavHost. The mini player's cover flies into Now Playing (shared element); swipe the mini
 * player up to open, drag Now Playing down to close, predictive back previews the close.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PlayerHost(
    onOpenBook: (Long) -> Unit,
    modifier: Modifier = Modifier,
    /** Bottom bar height above the system inset; the mini player floats above it. */
    bottomBarHeight: Dp = 0.dp,
    /** Navigation rail width at the start edge; the mini player stays clear of it. */
    startInset: Dp = 0.dp,
    viewModel: PlayerViewModel = hiltViewModel(),
    content: @Composable BoxScope.() -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val transcript by viewModel.transcript.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(false) }
    var miniHiddenForBook by rememberSaveable { mutableStateOf<Long?>(null) }
    var backProgress by remember { mutableFloatStateOf(0f) }
    // Now Playing's drag-to-close offset in px. Plain state: drag deltas apply in the same frame,
    // no coroutine per touch event.
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val stagePill = rememberStagePillState()
    val expandedNow by rememberUpdatedState(expanded)
    val resources = LocalResources.current
    val now = state.nowPlaying
    val chrome = LocalAppChrome.current
    SideEffect { chrome.openNowPlaying = { if (state.nowPlaying != null) expanded = true } }
    val miniVisible = now != null && miniHiddenForBook != now.bookId && !chrome.isMiniPlayerHidden
    val spacing = ChapterTheme.spacing
    val chromeHeight = bottomBarHeight + if (miniVisible) spacing.miniPlayerHeight + spacing.miniPlayerInset * 2 else 0.dp
    SideEffect {
        chrome.bottomChromeHeight = chromeHeight
        chrome.startChromeWidth = startInset
    }
    // Keeps the last book on screen while the mini player slides away.
    val lastNow = remember { mutableStateOf(now) }
    SideEffect { if (now != null) lastNow.value = now }

    // A swiped-away mini player comes back as soon as playback starts again.
    LaunchedEffect(now?.isPlaying, now?.bookId) {
        if (now?.isPlaying == true || now?.bookId != miniHiddenForBook) miniHiddenForBook = null
    }
    // Nothing to show → close Now Playing.
    LaunchedEffect(now == null) { if (now == null) expanded = false }
    // Start from the top every time Now Playing opens (the close keeps the dragged position so the
    // exit slide continues from where the finger let go).
    LaunchedEffect(expanded) { if (expanded) { settleJob?.cancel(); dragOffset = 0f } }

    // "Jumped to 2:14:05 — Undo" after any jump of more than a minute.
    LaunchedEffect(viewModel, resources) {
        viewModel.seekJumps.collect { jump ->
            snackbar.currentSnackbarData?.dismiss()
            val message = resources.getString(R.string.player_jumped_to, formatClock(jump.toGlobalMs))
            if (expandedNow) {
                // On Now Playing the undo sits in the pill above the dock, not over it.
                stagePill.show(message, resources.getString(R.string.player_undo)) { viewModel.undo(jump) }
                return@collect
            }
            val result = snackbar.showSnackbar(
                message = message,
                actionLabel = resources.getString(R.string.player_undo),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undo(jump)
        }
    }

    val actions = remember(viewModel, onOpenBook) {
        NowPlayingActions(
            onCollapse = { expanded = false },
            onPlayPause = viewModel::playPause,
            onSkipBack = viewModel::skipBack,
            onSkipForward = viewModel::skipForward,
            onSeekBy = viewModel::seekBy,
            onNextChapter = viewModel::nextChapter,
            onPreviousChapter = viewModel::previousChapter,
            onSeek = viewModel::seekTo,
            onChapter = viewModel::playChapter,
            onBookmark = viewModel::playBookmark,
            onSpeed = viewModel::setSpeed,
            onSpeedScope = viewModel::setSpeedScopeAllBooks,
            onAddBookmark = viewModel::addBookmark,
            onEditBookmark = viewModel::updateBookmark,
            onDeleteBookmark = viewModel::deleteBookmark,
            onRestart = { viewModel.restart() },
            onPlayNextInSeries = { viewModel.playNextInSeries() },
            onRepeatChapter = viewModel::setRepeatChapter,
            onOpenBook = { id -> expanded = false; onOpenBook(id) },
            onRestoreSleep = viewModel::restoreSleepTimer,
            sound = SoundActions(
                onSkipSilence = viewModel::setSkipSilence,
                onMono = viewModel::setMonoAudio,
                onVoiceBoost = viewModel::setVoiceBoostDb,
                onEqualizer = viewModel::setEqualizer,
                onReset = viewModel::resetSound,
            ),
            onShowText = viewModel::setTextVisible,
            onTextRetry = viewModel::retryText,
            onTextDownload = viewModel::downloadTextLanguage,
            sleep = SleepTimerActions(
                onMinutes = viewModel::setSleepTimer,
                onEndOfChapter = viewModel::setSleepTimerEndOfChapter,
                onCancel = viewModel::cancelSleepTimer,
                onExtend = viewModel::extendSleepTimer,
                onAddMinutes = viewModel::addSleepMinutes,
            ),
            onRate = viewModel::setRating,
            onReviewNote = viewModel::setReviewNote,
        )
    }

    SharedTransitionLayout(modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalCoverTransition provides CoverTransition(this, if (expanded) now?.bookId else null)) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
                content()

                AnimatedVisibility(
                    visible = miniVisible,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(start = startInset, bottom = bottomBarHeight),
                    enter = slideInVertically(tween(ChapterMotion.MEDIUM, easing = ChapterMotion.EmphasizedDecelerate)) { it } + fadeIn(tween(ChapterMotion.SHORT)),
                    exit = slideOutVertically(tween(ChapterMotion.MEDIUM, easing = ChapterMotion.EmphasizedAccelerate)) { it } + fadeOut(tween(ChapterMotion.SHORT)),
                ) {
                    val mini = now ?: lastNow.value ?: return@AnimatedVisibility
                    MiniPlayer(
                        state = mini,
                        chapterTitle = mini.problem?.let { stringResource(it.messageRes) } ?: state.currentChapter?.title,
                        onOpen = { expanded = true },
                        onPlayPause = viewModel::playPause,
                        onForward = viewModel::skipForward,
                        forwardSeconds = (state.skipForwardMs / 1_000).toInt(),
                        onSwipeDown = { if (!mini.isPlaying) miniHiddenForBook = mini.bookId },
                        coverModifier = Modifier.sharedCover(mini.bookId),
                    )
                }

                AnimatedVisibility(
                    visible = expanded && now != null,
                    enter = slideInVertically(tween(ChapterMotion.LONG, easing = ChapterMotion.EmphasizedDecelerate)) { it / 3 } +
                        fadeIn(tween(ChapterMotion.MEDIUM)),
                    exit = slideOutVertically(tween(ChapterMotion.MEDIUM, easing = ChapterMotion.EmphasizedDecelerate)) { it } +
                        fadeOut(tween(ChapterMotion.MEDIUM, delayMillis = ChapterMotion.SHORT / 2)),
                ) {
                    val coverTarget = now?.bookId?.let { id ->
                        Modifier.sharedElement(rememberSharedContentState(coverKey(id)), animatedVisibilityScope = this@AnimatedVisibility)
                    } ?: Modifier
                    // The drag is detected on this box, which never moves; only the screen inside is
                    // offset. Detecting it on the moving layer made each delta fight the last one (jitter).
                    Box(
                        Modifier
                            .fillMaxSize()
                            .draggable(
                                orientation = Orientation.Vertical,
                                state = rememberDraggableState { delta ->
                                    dragOffset = (dragOffset + delta).coerceAtLeast(0f)
                                },
                                onDragStarted = { settleJob?.cancel() },
                                onDragStopped = { velocity ->
                                    val pastThreshold = dragOffset > heightPx * DISMISS_FRACTION && velocity > -DISMISS_VELOCITY
                                    if (pastThreshold || velocity > DISMISS_VELOCITY) {
                                        expanded = false
                                    } else {
                                        settleJob = scope.launch {
                                            animate(dragOffset, 0f, velocity, ChapterMotion.spatialDefault()) { value, _ -> dragOffset = value }
                                        }
                                    }
                                },
                            ),
                    ) {
                        NowPlayingScreen(
                            state = state,
                            actions = actions,
                            transcript = transcript,
                            coverModifier = coverTarget,
                            pill = stagePill,
                            modifier = Modifier
                                .offset { IntOffset(0, dragOffset.roundToInt()) }
                                .graphicsLayer {
                                    // Predictive back preview: shrink + drop slightly while the gesture is in progress.
                                    val scale = 1f - 0.1f * backProgress
                                    scaleX = scale
                                    scaleY = scale
                                    translationY = size.height * 0.05f * backProgress
                                },
                        )
                    }
                }

                SnackbarHost(
                    hostState = snackbar,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = if (expanded) 0.dp else startInset, bottom = if (expanded) 16.dp else chromeHeight + 8.dp),
                )
            }
        }
    }

    PredictiveBackHandler(enabled = expanded) { progress ->
        try {
            progress.collect { backProgress = it.progress }
            expanded = false
        } catch (e: CancellationException) {
            throw e
        } finally {
            backProgress = 0f
        }
    }
}

private const val DISMISS_FRACTION = 0.22f
private const val DISMISS_VELOCITY = 2_000f

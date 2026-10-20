package com.audio.nplayer.feature.player

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.theme.ChapterMotion
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import kotlinx.coroutines.CancellationException

/**
 * Hosts the persistent mini player, the Now Playing overlay and the seek-undo snackbar above
 * the app's NavHost. M5 adds drag-to-expand, the shared cover transition and the palette background.
 */
@Composable
fun PlayerHost(
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = hiltViewModel(),
    content: @Composable BoxScope.() -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(false) }
    var backProgress by remember { mutableFloatStateOf(0f) }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current

    // "Jumped to 2:14:05 — Undo" after any jump of more than a minute.
    LaunchedEffect(viewModel, resources) {
        viewModel.seekJumps.collect { jump ->
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = resources.getString(R.string.player_jumped_to, formatClock(jump.toGlobalMs)),
                actionLabel = resources.getString(R.string.player_undo),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undo(jump)
        }
    }

    val actions = remember(viewModel) {
        NowPlayingActions(
            onCollapse = { expanded = false },
            onPlayPause = viewModel::playPause,
            onSkipBack = viewModel::skipBack,
            onSkipForward = viewModel::skipForward,
            onNextChapter = viewModel::nextChapter,
            onPreviousChapter = viewModel::previousChapter,
            onSeek = viewModel::seekTo,
            onChapter = viewModel::playChapter,
            onBookmark = viewModel::playBookmark,
            onSpeed = viewModel::setSpeed,
            onAddBookmark = viewModel::addBookmark,
            onEditBookmark = viewModel::updateBookmark,
            onDeleteBookmark = viewModel::deleteBookmark,
            onRestart = { viewModel.restart() },
        )
    }

    Box(modifier.fillMaxSize()) {
        content()

        state.nowPlaying?.let { now ->
            MiniPlayer(
                state = now,
                chapterTitle = state.currentChapter?.title,
                onOpen = { expanded = true },
                onPlayPause = viewModel::playPause,
                onForward = viewModel::skipForward,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = slideInVertically(tween(ChapterMotion.MEDIUM, easing = ChapterMotion.EmphasizedDecelerate)) { it } + fadeIn(),
            exit = slideOutVertically(tween(ChapterMotion.MEDIUM, easing = ChapterMotion.EmphasizedAccelerate)) { it } + fadeOut(),
        ) {
            NowPlayingScreen(
                state = state,
                actions = actions,
                modifier = Modifier.graphicsLayer {
                    // Predictive back preview: shrink + drop slightly while the gesture is in progress.
                    val scale = 1f - 0.1f * backProgress
                    scaleX = scale
                    scaleY = scale
                    translationY = size.height * 0.05f * backProgress
                },
            )
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (expanded) 16.dp else ChapterTheme.spacing.miniPlayerHeight + 24.dp),
        )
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

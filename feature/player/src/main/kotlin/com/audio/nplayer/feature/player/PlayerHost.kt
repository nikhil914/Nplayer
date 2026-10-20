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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.theme.ChapterMotion
import kotlinx.coroutines.CancellationException

/**
 * Hosts the persistent mini player and the Now Playing overlay above the app's NavHost.
 * M1: open/close + predictive back. M5: drag-to-expand, shared cover transition, palette bg.
 */
@Composable
fun PlayerHost(
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = hiltViewModel(),
    content: @Composable BoxScope.() -> Unit,
) {
    val nowPlaying by viewModel.nowPlaying.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(false) }
    var backProgress by remember { mutableFloatStateOf(0f) }

    Box(modifier.fillMaxSize()) {
        content()

        nowPlaying?.let { state ->
            MiniPlayer(
                state = state,
                onOpen = { expanded = true },
                onPlayPause = viewModel::playPause,
                onForward = viewModel::forward,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = slideInVertically(tween(ChapterMotion.MEDIUM, easing = ChapterMotion.EmphasizedDecelerate)) { it } + fadeIn(),
            exit = slideOutVertically(tween(ChapterMotion.MEDIUM, easing = ChapterMotion.EmphasizedAccelerate)) { it } + fadeOut(),
        ) {
            NowPlayingScreen(
                state = nowPlaying,
                onCollapse = { expanded = false },
                onPlayPause = viewModel::playPause,
                onForward = viewModel::forward,
                onRewind = viewModel::rewind,
                onNextChapter = viewModel::nextChapter,
                onPreviousChapter = viewModel::previousChapter,
                modifier = Modifier.graphicsLayer {
                    // Predictive back preview: shrink + drop slightly while the gesture is in progress.
                    val scale = 1f - 0.1f * backProgress
                    scaleX = scale
                    scaleY = scale
                    translationY = size.height * 0.05f * backProgress
                },
            )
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

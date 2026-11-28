package com.audio.nplayer.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.component.ChapterMiniProgress
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.designsystem.theme.floatingElevation
import com.audio.nplayer.core.model.NowPlaying

/** Persistent mini player: cover, title, chapter, thin progress line, play/pause, +30 s. */
@Composable
internal fun MiniPlayer(
    state: NowPlaying,
    chapterTitle: String?,
    onOpen: () -> Unit,
    onPlayPause: () -> Unit,
    onForward: () -> Unit,
    modifier: Modifier = Modifier,
    forwardSeconds: Int = 30,
    coverModifier: Modifier = Modifier,
    /** Swipe down on the mini player (only acted on while paused: hides it). */
    onSwipeDown: () -> Unit = {},
) {
    val thresholdPx = with(LocalDensity.current) { 32.dp.toPx() }
    val open by rememberUpdatedState(onOpen)
    val swipeDown by rememberUpdatedState(onSwipeDown)
    val colors = ChapterTheme.colors
    val openLabel = stringResource(R.string.player_open)
    Surface(
        color = colors.sheet,
        contentColor = colors.onSurface,
        shape = ChapterTheme.shapes.miniPlayer,
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = ChapterTheme.spacing.miniPlayerInset, vertical = ChapterTheme.spacing.miniPlayerInset)
            .fillMaxWidth()
            .floatingElevation(ChapterTheme.shapes.miniPlayer)
            .pointerInput(Unit) {
                // Swipe up → Now Playing; swipe down → hide (when paused).
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onVerticalDrag = { change, amount -> total += amount; change.consume() },
                    onDragEnd = {
                        when {
                            total < -thresholdPx -> open()
                            total > thresholdPx -> swipeDown()
                        }
                    },
                )
            },
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clickable(onClick = onOpen)
                    .semantics { onClick(label = openLabel) { onOpen(); true } }
                    .height(ChapterTheme.spacing.miniPlayerHeight)
                    .padding(start = 10.dp, end = 4.dp),
            ) {
                BookCover(state.coverUri, state.bookTitle, coverModifier.size(44.dp), shape = ChapterTheme.shapes.artworkSmall)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(state.bookTitle, style = ChapterTheme.typography.listTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    (chapterTitle ?: state.chapterTitle)?.let {
                        Text(it, style = ChapterTheme.typography.listSubtitle, color = colors.onSurfaceMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                PlayPauseButton(isPlaying = state.isPlaying, onClick = onPlayPause)
                val haptics = ChapterTheme.haptics
                IconButton(onClick = { haptics.skip(); onForward() }) {
                    ChapterIconImage(
                        skipForwardIcon(forwardSeconds),
                        contentDescription = pluralStringResource(R.plurals.player_forward_seconds, forwardSeconds, forwardSeconds),
                    )
                }
            }
            ChapterMiniProgress(
                progress = { state.progressFraction },
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 4.dp),
            )
        }
    }
}

@Composable
internal fun PlayPauseButton(isPlaying: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = ChapterTheme.haptics
    IconButton(onClick = { if (isPlaying) haptics.pause() else haptics.play(); onClick() }, modifier = modifier) {
        ChapterIconImage(
            icon = if (isPlaying) ChapterIcons.Pause else ChapterIcons.Play,
            contentDescription = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
        )
    }
}

internal val NowPlaying.progressFraction: Float
    get() = if (totalDurationMs <= 0) 0f else (globalPositionMs.toFloat() / totalDurationMs).coerceIn(0f, 1f)

internal val PreviewNowPlaying = NowPlaying(
    bookId = 1, bookTitle = "The Long Voyage", author = "A. Writer", chapterTitle = "Chapter 4 — Harbour Lights",
    chapterIndex = 3, chapterCount = 23, coverUri = null, isPlaying = true,
    globalPositionMs = 3_600_000, totalDurationMs = 36_000_000, speed = 1.25f,
)

@PreviewLightDark
@Composable
private fun MiniPlayerPreview() {
    ChapterTheme { MiniPlayer(PreviewNowPlaying, "Chapter 4 — Harbour Lights", {}, {}, {}) }
}

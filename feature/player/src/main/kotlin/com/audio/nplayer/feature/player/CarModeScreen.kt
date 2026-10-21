package com.audio.nplayer.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

/**
 * In-app car mode for phones without Android Auto: six huge buttons, big text, screen kept on.
 * Always dark, controls never mirrored.
 */
@Composable
internal fun CarModeScreen(state: PlayerUiState, actions: NowPlayingActions, onExit: () -> Unit) {
    Dialog(onDismissRequest = onExit, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        KeepScreenOn()
        val now = state.nowPlaying
        val back = (state.skipBackMs / 1_000).toInt()
        val forward = (state.skipForwardMs / 1_000).toInt()
        Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onExit, modifier = Modifier.size(64.dp)) {
                    ChapterIconImage(ChapterIcons.Close, contentDescription = stringResource(R.string.car_exit), tint = Color.White, modifier = Modifier.size(36.dp))
                }
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(now?.bookTitle.orEmpty(), color = Color.White.copy(alpha = 0.7f), fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        state.currentChapter?.title ?: now?.chapterTitle.orEmpty(),
                        color = Color.White, fontSize = 26.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.car_time, formatClock(state.chapterPositionMs), formatClock(state.chapterDurationMs)),
                color = Color.White, fontSize = 34.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CarButton(ChapterIcons.SkipPrevious, stringResource(R.string.player_previous_chapter), actions.onPreviousChapter)
                        val playing = now?.isPlaying == true
                        CarButton(
                            if (playing) ChapterIcons.Pause else ChapterIcons.Play,
                            stringResource(if (playing) R.string.player_pause else R.string.player_play),
                            actions.onPlayPause,
                            highlighted = true,
                        )
                        CarButton(ChapterIcons.SkipNext, stringResource(R.string.player_next_chapter), actions.onNextChapter)
                    }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CarButton(skipBackIcon(back), pluralStringResource(R.plurals.player_rewind_seconds, back, back), actions.onSkipBack)
                        CarButton(ChapterIcons.Bookmark, stringResource(R.string.car_bookmark), { actions.onAddBookmark(null) })
                        CarButton(skipForwardIcon(forward), pluralStringResource(R.plurals.player_forward_seconds, forward, forward), actions.onSkipForward)
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.CarButton(icon: ChapterIcon, label: String, onClick: () -> Unit, highlighted: Boolean = false) {
    Surface(
        onClick = onClick,
        modifier = Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = label },
        shape = ChapterTheme.shapes.cardGroup,
        color = if (highlighted) ChapterTheme.colors.accent else Color.White.copy(alpha = 0.12f),
        contentColor = Color.White,
    ) {
        Box(contentAlignment = Alignment.Center) {
            ChapterIconImage(icon, contentDescription = null, modifier = Modifier.size(56.dp))
        }
    }
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

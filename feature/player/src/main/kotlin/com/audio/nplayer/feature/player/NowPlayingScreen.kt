package com.audio.nplayer.feature.player

import androidx.compose.foundation.background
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
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.NowPlaying

/** M1 layout skeleton of Now Playing. Palette background, scrubber and sheets come in M5. */
@Composable
internal fun NowPlayingScreen(
    state: NowPlaying?,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onForward: () -> Unit,
    onRewind: () -> Unit,
    onNextChapter: () -> Unit,
    onPreviousChapter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChapterTheme.colors
    Box(modifier.fillMaxSize().background(colors.background)) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCollapse) {
                    ChapterIconImage(ChapterIcons.ExpandMore, contentDescription = stringResource(R.string.player_collapse))
                }
                Spacer(Modifier.weight(1f))
                Text(stringResource(R.string.player_now_playing), style = ChapterTheme.typography.label, color = colors.onSurfaceMuted)
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(48.dp))
            }
            Spacer(Modifier.height(24.dp))
            if (state != null) {
                BookCover(state.coverUri, state.bookTitle, Modifier.fillMaxWidth(0.86f).aspectRatio(1f))
            } else {
                Box(
                    Modifier.fillMaxWidth(0.86f).aspectRatio(1f).clip(ChapterTheme.shapes.artwork).background(colors.accentContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    ChapterIconImage(ChapterIcons.AutoStories, contentDescription = null, tint = colors.onAccentContainer, modifier = Modifier.size(72.dp))
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(
                state?.bookTitle ?: stringResource(R.string.player_nothing_playing),
                style = ChapterTheme.typography.displayTitle,
                color = colors.onSurface,
            )
            state?.author?.let { Text(it, style = ChapterTheme.typography.listSubtitle, color = colors.onSurfaceMuted) }
            state?.let {
                Text(
                    stringResource(R.string.player_chapter_of, it.chapterIndex + 1, it.chapterCount),
                    style = ChapterTheme.typography.caption,
                    color = colors.accent,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            TransportRow(
                isPlaying = state?.isPlaying == true,
                onPlayPause = onPlayPause,
                onForward = onForward,
                onRewind = onRewind,
                onNextChapter = onNextChapter,
                onPreviousChapter = onPreviousChapter,
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun TransportRow(
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onForward: () -> Unit,
    onRewind: () -> Unit,
    onNextChapter: () -> Unit,
    onPreviousChapter: () -> Unit,
) {
    val colors = ChapterTheme.colors
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TransportButton(ChapterIcons.SkipPrevious, stringResource(R.string.player_previous_chapter), onPreviousChapter)
        TransportButton(ChapterIcons.Replay30, stringResource(R.string.player_rewind_30), onRewind)
        FilledIconButton(
            onClick = onPlayPause,
            modifier = Modifier.size(76.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = colors.accent, contentColor = colors.onAccent),
        ) {
            ChapterIconImage(
                if (isPlaying) ChapterIcons.Pause else ChapterIcons.Play,
                contentDescription = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
                modifier = Modifier.size(40.dp),
            )
        }
        TransportButton(ChapterIcons.Forward30, stringResource(R.string.player_forward_30), onForward)
        TransportButton(ChapterIcons.SkipNext, stringResource(R.string.player_next_chapter), onNextChapter)
    }
}

@Composable
private fun TransportButton(icon: ChapterIcon, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(56.dp)) {
        ChapterIconImage(icon, contentDescription = description, modifier = Modifier.size(30.dp))
    }
}

@PreviewLightDark
@Composable
private fun NowPlayingPreview() {
    ChapterTheme { NowPlayingScreen(PreviewNowPlaying, {}, {}, {}, {}, {}, {}) }
}

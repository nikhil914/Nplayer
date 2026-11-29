package com.audio.nplayer.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.R
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

/** What a one-tap play button on a book does right now. */
enum class PlayDiscState { PLAY, PAUSE, REPLAY }

/**
 * One-tap play/pause/replay disc for book rows, grid cells and Home covers (redesign N6):
 * a `secondaryContainer` circle of [diameter] inside a [target] touch area.
 */
@Composable
fun PlayDisc(
    state: PlayDiscState,
    bookTitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 40.dp,
    target: Dp = 48.dp,
    container: Color = ChapterTheme.colors.secondaryContainer,
    content: Color = ChapterTheme.colors.onSecondaryContainer,
) {
    val haptics = ChapterTheme.haptics
    val label = when (state) {
        PlayDiscState.PLAY -> stringResource(R.string.cd_play_book, bookTitle)
        PlayDiscState.PAUSE -> stringResource(R.string.cd_pause_book, bookTitle)
        PlayDiscState.REPLAY -> stringResource(R.string.cd_replay_book, bookTitle)
    }
    Box(
        modifier
            .size(target)
            .clip(ChapterTheme.shapes.pill)
            .clickable(role = Role.Button, onClickLabel = label) {
                if (state == PlayDiscState.PAUSE) haptics.pause() else haptics.play()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(diameter).clip(ChapterTheme.shapes.pill).background(container), contentAlignment = Alignment.Center) {
            ChapterIconImage(
                icon = when (state) {
                    PlayDiscState.PLAY -> ChapterIcons.Play
                    PlayDiscState.PAUSE -> ChapterIcons.Pause
                    PlayDiscState.REPLAY -> ChapterIcons.Replay
                },
                contentDescription = label,
                tint = content,
                modifier = Modifier.size(diameter * 0.55f),
            )
        }
    }
}

package com.audio.nplayer.feature.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.audio.nplayer.core.designsystem.component.SkipIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterMotion
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.designsystem.theme.StageColors

/** Transport sizes (Appendix 2 §4.3, §12): normal phones and the 320 dp minimum. */
internal data class TransportSizes(val chapter: Dp, val skip: Dp, val play: Dp) {
    companion object {
        val Normal = TransportSizes(chapter = 56.dp, skip = 64.dp, play = 80.dp)
        val Narrow = TransportSizes(chapter = 56.dp, skip = 56.dp, play = 72.dp)
    }
}

/** Long-press on a skip button jumps 2 minutes ("I dozed off for a bit"). */
internal const val LONG_SKIP_MS = 120_000L

/**
 * prev chapter · skip back · play · skip forward · next chapter. Never mirrored in RTL.
 * Books without chapters hide the chapter buttons.
 */
@Composable
internal fun TransportRow(
    state: PlayerUiState,
    stage: StageColors,
    actions: NowPlayingActions,
    sizes: TransportSizes,
    onPreviousChapter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isPlaying = state.nowPlaying?.isPlaying == true
    val backSeconds = (state.skipBackMs / 1_000).toInt()
    val forwardSeconds = (state.skipForwardMs / 1_000).toInt()
    val hasChapters = state.chapters.size > 1 || (state.chapters.isEmpty() && (state.nowPlaying?.chapterCount ?: 0) > 1)
    val haptics = ChapterTheme.haptics
    val back2 = stringResource(R.string.cd_back_2_min)
    val forward2 = stringResource(R.string.cd_forward_2_min)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        if (hasChapters) {
            ChapterButton(ChapterIcons.SkipPrevious, stringResource(R.string.player_previous_chapter), sizes.chapter) { haptics.skip(); onPreviousChapter() }
        }
        SkipButton(
            seconds = backSeconds,
            forward = false,
            description = pluralStringResource(R.plurals.player_rewind_seconds, backSeconds, backSeconds),
            longDescription = back2,
            size = sizes.skip,
            onClick = { haptics.skip(); actions.onSkipBack() },
            onLongClick = { haptics.longPress(); actions.onSeekBy(-LONG_SKIP_MS) },
        )
        PlayButton(isPlaying, stage, sizes.play) {
            if (isPlaying) haptics.pause() else haptics.play()
            actions.onPlayPause()
        }
        SkipButton(
            seconds = forwardSeconds,
            forward = true,
            description = pluralStringResource(R.plurals.player_forward_seconds, forwardSeconds, forwardSeconds),
            longDescription = forward2,
            size = sizes.skip,
            onClick = { haptics.skip(); actions.onSkipForward() },
            onLongClick = { haptics.longPress(); actions.onSeekBy(LONG_SKIP_MS) },
        )
        if (hasChapters) {
            ChapterButton(ChapterIcons.SkipNext, stringResource(R.string.player_next_chapter), sizes.chapter) { haptics.skip(); actions.onNextChapter() }
        }
    }
}

/**
 * White play disc with a cover-hue glyph. Shape morph (A4 #10): rounded square while paused
 * (the "press me" state), circle while playing. With reduced motion it stays a circle.
 */
@Composable
internal fun PlayButton(isPlaying: Boolean, stage: StageColors, size: Dp, onClick: () -> Unit) {
    val reduced = ChapterTheme.reducedMotion
    val circle = size / 2
    val target = if (isPlaying || reduced) circle else size * PAUSED_CORNER_FRACTION
    val corner by animateDpAsState(target, tween(if (reduced) 0 else ChapterMotion.MEDIUM, easing = ChapterMotion.Emphasized), label = "playShape")
    val description = stringResource(if (isPlaying) R.string.player_pause else R.string.player_play)
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(stage.played)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        ChapterIconImage(
            if (isPlaying) ChapterIcons.Pause else ChapterIcons.Play,
            contentDescription = null,
            tint = stage.playIcon,
            modifier = Modifier.size(size / 2),
        )
    }
}

/** 28 dp corner on the 80 dp disc. */
private const val PAUSED_CORNER_FRACTION = 0.35f

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SkipButton(
    seconds: Int,
    forward: Boolean,
    description: String,
    longDescription: String,
    size: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(size)
            .clip(ChapterTheme.shapes.pill)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(bounded = false, radius = size / 2),
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = longDescription,
                role = Role.Button,
            )
            .semantics {
                contentDescription = description
                customActions = listOf(CustomAccessibilityAction(longDescription) { onLongClick(); true })
            },
        contentAlignment = Alignment.Center,
    ) {
        SkipIcon(seconds = seconds, forward = forward, size = size / 2)
    }
}

@Composable
private fun ChapterButton(icon: com.audio.nplayer.core.designsystem.icon.ChapterIcon, description: String, size: Dp, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(size)) {
        ChapterIconImage(icon, contentDescription = description, modifier = Modifier.size(size / 2))
    }
}

package com.audio.nplayer.feature.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.ChapterSegmentedProgress
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.component.formatTimeLeft
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.designsystem.theme.StageColors
import com.audio.nplayer.core.media.logic.Speed
import kotlin.math.roundToInt

/**
 * Whole-book strip (Appendix 2 §4.1): label row ("Chapter 4 of 23" · "6h 40m left") over a 4 dp
 * strip with one segment per chapter and bookmark ticks above it. Display-only for dragging;
 * a tap opens the chapters sheet. Books without chapters show the label row only.
 */
@Composable
internal fun BookStrip(state: PlayerUiState, stage: StageColors, onOpenChapters: () -> Unit, modifier: Modifier = Modifier) {
    val now = state.nowPlaying
    val total = (now?.totalDurationMs ?: 0L).coerceAtLeast(1L)
    val hasChapters = state.chapters.size > 1
    val left = if (hasChapters) {
        stringResource(R.string.player_chapter_of, state.currentChapterIndex.coerceAtLeast(0) + 1, state.chapters.size)
    } else {
        stringResource(R.string.player_whole_book)
    }
    val remaining = formatTimeLeft(Speed.remainingAtSpeed(total - (now?.globalPositionMs ?: 0L), now?.speed ?: 1f).coerceAtLeast(0))
    val description = stringResource(R.string.cd_book_strip, left, remaining)
    Column(
        modifier
            .fillMaxWidth()
            .clickable(enabled = now != null, onClickLabel = stringResource(R.string.cd_chapters), onClick = onOpenChapters)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                if (now != null) onClick { onOpenChapters(); true }
            }
            .padding(vertical = 2.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(left, style = ChapterTheme.typography.time, color = stage.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(remaining, style = ChapterTheme.typography.time, color = stage.muted, maxLines = 1)
        }
        if (hasChapters) {
            Spacer(Modifier.height(2.dp))
            val segmentEnds = remember(state.chapters, total) { state.chapters.map { (it.globalEndMs.toFloat() / total).coerceIn(0f, 1f) } }
            val marks = remember(state.bookmarks, total) { state.bookmarks.map { (it.globalPositionMs.toFloat() / total).coerceIn(0f, 1f) } }
            Box(Modifier.fillMaxWidth().height(STRIP_BLOCK)) {
                // Bookmarks: 2 × 8 dp accent ticks rising above the strip.
                Canvas(Modifier.fillMaxWidth().height(STRIP_BLOCK)) {
                    val w = 2.dp.toPx()
                    val h = 8.dp.toPx()
                    marks.forEach { f ->
                        drawRoundRect(stage.accent, Offset((f * size.width - w / 2).coerceIn(0f, size.width - w), 0f), Size(w, h), CornerRadius(w / 2, w / 2))
                    }
                }
                ChapterSegmentedProgress(
                    progress = { ((now?.globalPositionMs ?: 0L).toFloat() / total) },
                    segmentEnds = segmentEnds,
                    color = stage.played,
                    trackColor = stage.track,
                    modifier = Modifier.fillMaxWidth().align(Alignment.BottomStart),
                )
            }
        }
    }
}

private val STRIP_BLOCK = 10.dp

/** Scrub factor for fine scrubbing: the further the finger moves up from the slider, the slower. */
internal fun scrubFactor(distanceUpDp: Float): Float = when {
    distanceUpDp < 48f -> 1f
    distanceUpDp < 120f -> 0.5f
    else -> 0.25f
}

/**
 * The chapter slider (Appendix 2 §4.1–4.2, Appendix 3 §8.3): 6 dp track that grows to 12 dp while
 * touched, a white handle (4 × 20 dp, 6 × 28 dp touched), a time bubble, fine scrubbing by moving
 * the finger up, and a clamp at the chapter ends. [onDrag] reports the previewed position.
 */
@Composable
internal fun ChapterSlider(
    positionMs: Long,
    lengthMs: Long,
    enabled: Boolean,
    stage: StageColors,
    onSeek: (Long) -> Unit,
    onDrag: (Long?) -> Unit,
    accessibilityActions: List<CustomAccessibilityAction>,
    modifier: Modifier = Modifier,
) {
    val haptics = ChapterTheme.haptics
    val reduced = ChapterTheme.reducedMotion
    val length = lengthMs.coerceAtLeast(1L)
    val resting = (positionMs.toFloat() / length).coerceIn(0f, 1f)
    var drag by remember { mutableStateOf<Float?>(null) }
    var factor by remember { mutableStateOf(1f) }
    val currentResting by rememberUpdatedState(resting)
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentLength by rememberUpdatedState(length)
    val shown = drag ?: resting
    val touched = drag != null
    val trackHeight by animateDpAsState(if (touched) 12.dp else 6.dp, if (reduced) spring(stiffness = 10_000f) else spring(stiffness = 1_400f), label = "track")
    val label = stringResource(R.string.cd_seek_slider)
    val state = formatClock((shown * length).toLong())
    Box(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                contentDescription = label
                stateDescription = state
                progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                customActions = accessibilityActions
                if (!enabled) disabled()
                setProgress { v -> currentOnSeek((v.coerceIn(0f, 1f) * currentLength).toLong()); true }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val original = currentResting
                    var fraction = (down.position.x / size.width).coerceIn(0f, 1f)
                    var lastX = down.position.x
                    var atEdge = fraction <= 0f || fraction >= 1f
                    var side = fraction >= original
                    haptics.segmentTick()
                    drag = fraction
                    currentOnDrag((fraction * currentLength).toLong())
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        val dx = change.position.x - lastX
                        lastX = change.position.x
                        val upDp = ((0f - change.position.y) / density).coerceAtLeast(0f)
                        factor = scrubFactor(upDp)
                        fraction = (fraction + dx / size.width * factor).coerceIn(0f, 1f)
                        val edge = fraction <= 0f || fraction >= 1f
                        if (edge && !atEdge) haptics.segmentTick() // clamp at the chapter end
                        atEdge = edge
                        val nowSide = fraction >= original
                        if (nowSide != side) haptics.threshold() // passed the original position
                        side = nowSide
                        drag = fraction
                        currentOnDrag((fraction * currentLength).toLong())
                        if (change.positionChange() != Offset.Zero) change.consume()
                    }
                    currentOnSeek((fraction * currentLength).toLong())
                    drag = null
                    factor = 1f
                    currentOnDrag(null)
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(Modifier.fillMaxWidth().height(28.dp)) {
            val h = trackHeight.toPx()
            val y = (size.height - h) / 2
            val r = CornerRadius(h / 2, h / 2)
            val alpha = if (enabled) 1f else 0.38f
            drawRoundRect(stage.track.copy(alpha = stage.track.alpha * alpha), Offset(0f, y), Size(size.width, h), r)
            val playedW = (shown * size.width).coerceAtLeast(h)
            drawRoundRect(stage.played.copy(alpha = alpha), Offset(0f, y), Size(playedW, h), r)
            if (enabled) {
                val hw = (if (touched) 6.dp else 4.dp).toPx()
                val hh = (if (touched) 28.dp else 20.dp).toPx()
                val x = (shown * size.width - hw / 2).coerceIn(0f, size.width - hw)
                drawRoundRect(stage.played, Offset(x, (size.height - hh) / 2), Size(hw, hh), CornerRadius(hw / 2, hw / 2))
            }
        }
        if (touched) {
            val scrubLabel = when (factor) {
                0.5f -> stringResource(R.string.player_scrub_half)
                0.25f -> stringResource(R.string.player_scrub_quarter)
                else -> null
            }
            Surface(
                shape = ChapterTheme.shapes.pill,
                color = stage.pill,
                contentColor = stage.onPill,
                modifier = Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(Constraints(maxWidth = constraints.maxWidth))
                    val center = (shown * constraints.maxWidth).roundToInt()
                    val x = (center - placeable.width / 2).coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
                    layout(0, 0) { placeable.place(x, -placeable.height - 20.dp.roundToPx()) }
                },
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(formatClock((shown * length).toLong()), style = ChapterTheme.typography.timeLarge, color = stage.onPill)
                    scrubLabel?.let { Text(it, style = ChapterTheme.typography.caption, color = stage.onPill) }
                }
            }
        }
    }
}

/** Elapsed in the chapter on the left, remaining (speed-adjusted) on the right, `timeLarge`. */
@Composable
internal fun TimeRow(positionMs: Long, lengthMs: Long, speed: Float, stage: StageColors, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(formatClock(positionMs), style = ChapterTheme.typography.timeLarge, color = stage.muted)
        Spacer(Modifier.weight(1f))
        Text(
            stringResource(R.string.player_time_remaining, formatClock(Speed.remainingAtSpeed((lengthMs - positionMs).coerceAtLeast(0), speed))),
            style = ChapterTheme.typography.timeLarge,
            color = stage.muted,
        )
    }
}

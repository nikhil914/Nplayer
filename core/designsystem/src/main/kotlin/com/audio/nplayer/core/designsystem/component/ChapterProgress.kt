package com.audio.nplayer.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

/*
 * The ChapterProgress family (redesign spec, Appendix 3 §8): round-capped bars with a visible
 * track (played vs track ≥ 3:1, track vs surface ≥ 1.4:1). Finished books show a full bar in
 * tertiary teal. Progress never animates during playback ticks.
 */

object ChapterProgressDefaults {
    /** `row`: book rows, Book detail header. */
    val RowHeight: Dp = 4.dp
    /** `mini`: inside the mini-player card. */
    val MiniHeight: Dp = 3.dp
    /** `cover`: on the artwork, inset 8 dp from its edges. */
    val CoverHeight: Dp = 4.dp
    val CoverInset: Dp = 8.dp
    /** `segmented`: gap between chapter segments. */
    val SegmentGap: Dp = 2.dp
    /** `ring`: stroke. */
    val RingStroke: Dp = 3.dp

    /** Below this width a played span is drawn as a dot, so it never looks like a stray tick. */
    internal const val MIN_VISIBLE_FRACTION = 0.004f
}

/**
 * Linear progress (`row` and `mini` variants).
 *
 * @param progress 0–1, read at draw time so playback ticks only redraw.
 * @param finished draws the whole bar in tertiary (book finished).
 * @param buffered optional 0–1 buffered-ahead end for streamed books.
 */
@Composable
fun ChapterProgressBar(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    height: Dp = ChapterProgressDefaults.RowHeight,
    finished: Boolean = false,
    buffered: (() -> Float)? = null,
    color: Color = if (finished) ChapterTheme.colors.tertiary else ChapterTheme.colors.accent,
    trackColor: Color = ChapterTheme.colors.progressTrack,
    bufferedColor: Color = ChapterTheme.colors.progressBuffered,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(
        modifier
            .progressSemantics(if (finished) 1f else progress().coerceIn(0f, 1f))
            .height(height),
    ) {
        drawPill(0f, 1f, trackColor, rtl)
        if (finished) {
            drawPill(0f, 1f, color, rtl)
            return@Canvas
        }
        buffered?.let { drawPill(0f, it().coerceIn(0f, 1f), bufferedColor, rtl) }
        drawPill(0f, progress().coerceIn(0f, 1f), color, rtl)
    }
}

/** `mini` variant: 3 dp, for the mini-player card. */
@Composable
fun ChapterMiniProgress(progress: () -> Float, modifier: Modifier = Modifier) =
    ChapterProgressBar(progress, modifier, height = ChapterProgressDefaults.MiniHeight)

/**
 * `cover` variant: drawn on the artwork itself (white on 40 % black). Place it at the bottom of
 * the cover with [ChapterProgressDefaults.CoverInset] padding.
 */
@Composable
fun ChapterCoverProgress(progress: () -> Float, modifier: Modifier = Modifier, finished: Boolean = false) =
    ChapterProgressBar(
        progress = progress,
        modifier = modifier,
        height = ChapterProgressDefaults.CoverHeight,
        finished = finished,
        color = if (finished) ChapterTheme.colors.tertiaryContainer else Color.White,
        trackColor = Color.Black.copy(alpha = 0.40f),
    )

/**
 * `segmented` variant: whole-book progress by chapter.
 *
 * @param segmentEnds cumulative end of each chapter as a 0–1 fraction of the book, ascending;
 *   the last value is 1. Segments narrower than their gap merge into their neighbour.
 */
@Composable
fun ChapterSegmentedProgress(
    progress: () -> Float,
    segmentEnds: List<Float>,
    modifier: Modifier = Modifier,
    finished: Boolean = false,
    color: Color = if (finished) ChapterTheme.colors.tertiary else ChapterTheme.colors.accent,
    trackColor: Color = ChapterTheme.colors.progressTrack,
) {
    val played = color
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(
        modifier
            .progressSemantics(if (finished) 1f else progress().coerceIn(0f, 1f))
            .height(ChapterProgressDefaults.RowHeight),
    ) {
        val gap = ChapterProgressDefaults.SegmentGap.toPx() / size.width
        val p = if (finished) 1f else progress().coerceIn(0f, 1f)
        var start = 0f
        for (end in segmentEnds.ifEmpty { listOf(1f) }) {
            val e = end.coerceIn(start, 1f)
            val visibleEnd = if (e < 1f) e - gap else e
            if (visibleEnd - start > gap) {
                drawPill(start, visibleEnd, trackColor, rtl)
                if (p > start) drawPill(start, minOf(p, visibleEnd), played, rtl)
                start = e
            }
        }
    }
}

/** `ring` variant: sleep timer around the moon icon. Depletes clockwise from 12 o'clock (not mirrored). */
@Composable
fun ChapterProgressRing(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    diameter: Dp = 44.dp,
    color: Color = ChapterTheme.colors.accent,
    trackColor: Color = ChapterTheme.colors.progressTrack,
) {
    Canvas(modifier.size(diameter).progressSemantics(progress().coerceIn(0f, 1f))) {
        val stroke = ChapterProgressDefaults.RingStroke.toPx()
        val inset = stroke / 2
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
        val sweep = 360f * progress().coerceIn(0f, 1f)
        if (sweep > 0f) {
            drawArc(color, -90f, sweep, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}

/** Indeterminate or determinate loading bar for long jobs (scan, sign-in): 4 dp, round. */
@Composable
fun ChapterLoadingBar(modifier: Modifier = Modifier, progress: (() -> Float)? = null) {
    val colors = ChapterTheme.colors
    val m = modifier.fillMaxWidth().height(ChapterProgressDefaults.RowHeight)
    if (progress == null) {
        LinearProgressIndicator(
            modifier = m,
            color = colors.accent,
            trackColor = colors.progressTrack,
            strokeCap = StrokeCap.Round,
        )
    } else {
        ChapterProgressBar(progress = progress, modifier = m)
    }
}

/** Draws a round-capped span from [from] to [to] (0–1 of the width), mirrored in RTL. */
private fun DrawScope.drawPill(from: Float, to: Float, color: Color, rtl: Boolean) {
    if (to - from < ChapterProgressDefaults.MIN_VISIBLE_FRACTION && from == 0f && to <= 0f) return
    val h = size.height
    val left = from * size.width
    val width = ((to - from) * size.width).coerceAtLeast(h)
    val x = if (rtl) size.width - left - width else left
    drawRoundRect(color, Offset(x, 0f), Size(width, h), CornerRadius(h / 2, h / 2))
}

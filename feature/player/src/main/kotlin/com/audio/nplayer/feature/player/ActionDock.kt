package com.audio.nplayer.feature.player

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.ChapterProgressRing
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.theme.ChapterHaptics
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.designsystem.theme.StageColors
import com.audio.nplayer.core.media.logic.Speed

/**
 * One slot of the action dock (Appendix 2 §3): 64 × 56 dp target, 24 dp icon, 12 sp label.
 * A live [value] replaces the label in the stage accent. Labels hide at large font sizes, values
 * never do. Every long-press action is also a TalkBack custom action.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DockSlot(
    label: String,
    value: String?,
    description: String,
    stage: StageColors,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    longClickLabel: String? = null,
    accessibilityActions: List<CustomAccessibilityAction> = emptyList(),
    dot: Boolean = false,
    icon: @Composable () -> Unit,
) {
    Column(
        modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = longClickLabel, role = Role.Button)
            .semantics {
                contentDescription = description
                if (accessibilityActions.isNotEmpty()) customActions = accessibilityActions
            }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
            icon()
            if (dot) {
                Box(Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-1).dp).size(6.dp).background(stage.accent, CircleShape))
            }
        }
        val text = value ?: label.takeIf { showLabel }
        if (text != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text,
                style = ChapterTheme.typography.caption,
                color = if (value != null) stage.accent else stage.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun DockIcon(icon: ChapterIcon) {
    ChapterIconImage(icon, contentDescription = null, modifier = Modifier.size(24.dp))
}

/** Sleep slot glyph: the moon, inside a depleting ring while a timer runs. */
@Composable
internal fun SleepGlyph(icon: ChapterIcon, progress: Float?, stage: StageColors) {
    if (progress == null) {
        DockIcon(icon)
        return
    }
    Box(contentAlignment = Alignment.Center) {
        ChapterProgressRing(progress = { progress }, diameter = 30.dp, color = stage.accent, trackColor = stage.track)
        ChapterIconImage(icon, contentDescription = null, modifier = Modifier.size(18.dp))
    }
}

/**
 * Horizontal drag on the Speed slot (Appendix 2 §5.1): one 0.05× step per 12 dp, a tick per step
 * and a stronger one on 1, 1.25, 1.5, 1.75 and 2×. [onPreview] gets the speed while dragging
 * (null when done); [onCommit] applies it on release.
 */
internal fun Modifier.speedDrag(
    enabled: Boolean,
    current: () -> Float,
    haptics: ChapterHaptics,
    onPreview: (Float?) -> Unit,
    onCommit: (Float) -> Unit,
): Modifier = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val start = Speed.normalize(current())
        var travelled = 0f
        val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
            change.consume()
            travelled = over
        } ?: return@awaitEachGesture
        val stepPx = 12.dp.toPx()
        var shown = start
        fun update() {
            val steps = (travelled / stepPx).toInt()
            val next = Speed.normalize(start + steps * Speed.STEP)
            if (next != shown) {
                shown = next
                if (Speed.isDetent(next)) haptics.segmentTick() else haptics.frequentTick()
            }
            onPreview(shown)
        }
        update()
        horizontalDrag(slop.id) { change ->
            travelled += change.positionChange().x
            change.consume()
            update()
        }
        onPreview(null)
        if (shown != start) onCommit(shown)
    }
}

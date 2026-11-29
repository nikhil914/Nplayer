package com.audio.nplayer.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.theme.ChapterMotion
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.designsystem.theme.StageColors
import kotlinx.coroutines.delay

/** One message in the pill above the dock: undo after a jump, "Bookmark added", long-press feedback. */
internal data class StagePill(
    val id: Long,
    val message: String,
    val actionLabel: String?,
    val durationMs: Long,
    val onAction: (() -> Unit)?,
)

/**
 * The Now Playing pill (redesign Appendix 2 §4.2, §3): shown above the dock instead of a
 * full-width snackbar, so it never covers the controls. A new message replaces the old one.
 */
@Stable
internal class StagePillState {
    var current: StagePill? by mutableStateOf(null)
        private set
    private var serial = 0L

    fun show(message: String, actionLabel: String? = null, durationMs: Long = UNDO_MS, onAction: (() -> Unit)? = null) {
        current = StagePill(++serial, message, actionLabel, durationMs, onAction)
    }

    fun dismiss(id: Long) {
        if (current?.id == id) current = null
    }

    companion object {
        /** Undo pills stay 8 s (spec `player.undoPillDuration`). */
        const val UNDO_MS = 8_000L
        /** Long-press feedback ("Skip silence on") stays 2 s. */
        const val NOTICE_MS = 2_000L
    }
}

@Composable
internal fun rememberStagePillState(): StagePillState = remember { StagePillState() }

@Composable
internal fun StagePillHost(state: StagePillState, stage: StageColors, modifier: Modifier = Modifier) {
    val pill = state.current
    // Keeps the last message on screen while the pill animates out.
    val last = remember { arrayOfNulls<StagePill>(1) }
    if (pill != null) last[0] = pill
    LaunchedEffect(pill?.id) {
        if (pill != null) {
            delay(pill.durationMs)
            state.dismiss(pill.id)
        }
    }
    AnimatedVisibility(
        visible = pill != null,
        modifier = modifier,
        enter = slideInVertically(tween(ChapterMotion.SHORT)) { it / 2 } + fadeIn(tween(ChapterMotion.SHORT)),
        exit = slideOutVertically(tween(ChapterMotion.SHORT)) { it / 2 } + fadeOut(tween(ChapterMotion.SHORT)),
    ) {
        val shown = pill ?: last[0] ?: return@AnimatedVisibility
        Surface(
            shape = ChapterTheme.shapes.pill,
            color = stage.pill,
            contentColor = stage.onPill,
            shadowElevation = 4.dp,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Row(
                Modifier.heightIn(min = 48.dp).widthIn(max = 420.dp).padding(start = 20.dp, end = if (shown.actionLabel != null) 4.dp else 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    shown.message,
                    style = ChapterTheme.typography.label,
                    color = stage.onPill,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).padding(vertical = 12.dp),
                )
                val action = shown.onAction
                if (shown.actionLabel != null && action != null) {
                    TextButton(onClick = { state.dismiss(shown.id); action() }) {
                        Text(shown.actionLabel, style = ChapterTheme.typography.labelLarge, color = stage.pillAction)
                    }
                }
            }
        }
    }
}

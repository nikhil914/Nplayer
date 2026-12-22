package com.audio.nplayer.feature.player

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.designsystem.theme.StageColors
import com.audio.nplayer.core.media.SleepTimerSession
import com.audio.nplayer.core.model.SleepTimerState

private const val PROMPT_MS = 60_000L

/** Time left while the "Still listening?" prompt shows (the last minute of a running countdown), else null. */
@Composable
internal fun rememberPromptRemaining(timer: SleepTimerState): Long? {
    val left = rememberSleepRemaining(timer) ?: return null
    val countdown = timer as? SleepTimerState.Countdown ?: return null
    return left.takeIf { countdown.running && countdown.totalMs > PROMPT_MS && it in 1..PROMPT_MS }
}

/** One large button, so it can be hit half asleep. */
@Composable
internal fun StillListeningPrompt(remainingMs: Long, stage: StageColors, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val minutes = SleepTimerSession.STILL_LISTENING_MINUTES
    val spoken = stringResource(R.string.cd_still_listening)
    val addSpoken = pluralStringResource(R.plurals.cd_add_minutes, minutes, minutes)
    Surface(shape = ChapterTheme.shapes.pill, color = stage.pill, contentColor = stage.onPill, shadowElevation = 4.dp, modifier = modifier) {
        Row(Modifier.heightIn(min = 56.dp).widthIn(max = 420.dp).padding(start = 20.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.still_listening, formatClock(remainingMs)),
                style = ChapterTheme.typography.label,
                color = stage.onPill,
                modifier = Modifier
                    .weight(1f, fill = false)
                    // Announced once, not every second.
                    .semantics { contentDescription = spoken; liveRegion = LiveRegionMode.Polite },
            )
            TextButton(onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = addSpoken }) {
                Text(stringResource(R.string.still_listening_add, minutes), style = ChapterTheme.typography.labelLarge, color = stage.pillAction)
            }
        }
    }
}

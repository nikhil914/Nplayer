package com.audio.nplayer.feature.player

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.component.PillButton
import com.audio.nplayer.core.designsystem.component.TextInputDialog
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.SleepSettings
import com.audio.nplayer.core.model.SleepTimerState
import kotlinx.coroutines.delay

/** Sleep-timer actions from Now Playing. */
internal class SleepTimerActions(
    val onMinutes: (Int) -> Unit = {},
    val onEndOfChapter: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onExtend: () -> Unit = {},
    /** "Still listening?" in the last minute: ten more minutes. */
    val onAddMinutes: () -> Unit = {},
)

/** Remaining time of a countdown, re-read every second while it runs. */
@Composable
internal fun rememberSleepRemaining(state: SleepTimerState): Long? {
    val countdown = state as? SleepTimerState.Countdown ?: return null
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(countdown) {
        while (countdown.running) {
            now = SystemClock.elapsedRealtime()
            delay(1_000)
        }
    }
    return countdown.remainingAt(now)
}

/** Short label for the timer chip: "12:34", "End of chapter" or null when off. */
@Composable
internal fun sleepChipLabel(state: SleepTimerState): String? = when (state) {
    SleepTimerState.Off -> null
    SleepTimerState.EndOfChapter -> stringResource(R.string.sleep_end_of_chapter_short)
    is SleepTimerState.Countdown -> formatClock(rememberSleepRemaining(state) ?: 0)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SleepTimerSheet(
    state: SleepTimerState,
    defaultMinutes: Int,
    actions: SleepTimerActions,
    onDismiss: () -> Unit,
) {
    val colors = ChapterTheme.colors
    var custom by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, shape = ChapterTheme.shapes.sheet, containerColor = colors.sheet) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.sleep_title), style = ChapterTheme.typography.label, color = colors.onSurfaceMuted)
            if (state != SleepTimerState.Off) ActiveTimer(state, actions, onDismiss)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SleepSettings.PRESET_MINUTES.forEach { minutes ->
                    FilterChip(
                        selected = minutes == defaultMinutes,
                        onClick = { actions.onMinutes(minutes); onDismiss() },
                        label = { Text(pluralStringResource(R.plurals.sleep_minutes, minutes, minutes), style = ChapterTheme.typography.time) },
                        shape = ChapterTheme.shapes.pill,
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.accentContainer, selectedLabelColor = colors.onAccentContainer),
                    )
                }
            }
            PillButton(stringResource(R.string.sleep_end_of_chapter), { actions.onEndOfChapter(); onDismiss() }, Modifier.fillMaxWidth())
            TextButton(onClick = { custom = true }) {
                Text(stringResource(R.string.sleep_custom), color = colors.accentText, style = ChapterTheme.typography.label)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    if (custom) {
        TextInputDialog(
            title = stringResource(R.string.sleep_custom),
            label = stringResource(R.string.sleep_custom_minutes),
            initial = defaultMinutes.toString(),
            onConfirm = { text ->
                text.toIntOrNull()?.takeIf { it in 1..MAX_CUSTOM_MINUTES }?.let { actions.onMinutes(it); onDismiss() }
                custom = false
            },
            onDismiss = { custom = false },
            confirmText = stringResource(R.string.sleep_start),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
    }
}

@Composable
private fun ActiveTimer(state: SleepTimerState, actions: SleepTimerActions, onDismiss: () -> Unit) {
    val colors = ChapterTheme.colors
    val headline = when (state) {
        is SleepTimerState.Countdown -> formatClock(rememberSleepRemaining(state) ?: 0)
        else -> stringResource(R.string.sleep_end_of_chapter)
    }
    Text(headline, style = ChapterTheme.typography.largeTitle, color = colors.onSurface)
    if (state is SleepTimerState.Countdown && !state.running) {
        Text(stringResource(R.string.sleep_paused_hint), style = ChapterTheme.typography.listSubtitle, color = colors.onSurfaceMuted)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state is SleepTimerState.Countdown) {
            TextButton(onClick = { actions.onExtend(); onDismiss() }) {
                Text(stringResource(R.string.sleep_restart), color = colors.accentText, style = ChapterTheme.typography.label)
            }
        }
        TextButton(onClick = { actions.onCancel(); onDismiss() }) {
            Text(stringResource(R.string.sleep_turn_off), color = colors.error, style = ChapterTheme.typography.label)
        }
    }
}

private const val MAX_CUSTOM_MINUTES = 600

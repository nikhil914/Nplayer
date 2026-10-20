package com.audio.nplayer.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.audio.nplayer.core.designsystem.R

/** "3h 12m", "45m", "<1m". */
@Composable
fun formatDuration(ms: Long): String {
    val totalMinutes = ms / 60_000
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 -> stringResource(R.string.duration_hours_minutes, hours.toInt(), minutes.toInt())
        totalMinutes > 0 -> stringResource(R.string.duration_minutes, minutes.toInt())
        else -> stringResource(R.string.duration_less_than_minute)
    }
}

/** "3h 12m left". */
@Composable
fun formatTimeLeft(ms: Long): String = stringResource(R.string.duration_left, formatDuration(ms))

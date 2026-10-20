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

/** Clock-style position: "2:14:05" or "14:05". Locale-independent digits (tabular font). */
fun formatClock(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0) / 1000)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(java.util.Locale.ROOT, h, m, s) else "%d:%02d".format(java.util.Locale.ROOT, m, s)
}

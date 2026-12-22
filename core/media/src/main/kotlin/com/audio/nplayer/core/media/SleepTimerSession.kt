package com.audio.nplayer.core.media

import android.os.Bundle
import androidx.media3.session.SessionCommand
import com.audio.nplayer.core.model.SleepTimerState

/**
 * Custom session commands and session extras for the sleep timer. The timer lives in the
 * service; the app sets it with these commands and reads its state from the session extras.
 */
object SleepTimerSession {
    const val SET_MINUTES = "com.audio.nplayer.sleep.SET_MINUTES"
    const val SET_END_OF_CHAPTER = "com.audio.nplayer.sleep.SET_END_OF_CHAPTER"
    const val CANCEL = "com.audio.nplayer.sleep.CANCEL"
    const val EXTEND = "com.audio.nplayer.sleep.EXTEND"
    /** Adds [ARG_MINUTES] (default [STILL_LISTENING_MINUTES]) to a running or just-fired timer. */
    const val ADD_MINUTES = "com.audio.nplayer.sleep.ADD_MINUTES"
    const val ARG_MINUTES = "minutes"
    const val STILL_LISTENING_MINUTES = 10

    val commands: List<SessionCommand> = listOf(SET_MINUTES, SET_END_OF_CHAPTER, CANCEL, EXTEND, ADD_MINUTES).map { SessionCommand(it, Bundle.EMPTY) }

    private const val KIND = "sleep_kind"
    private const val TOTAL = "sleep_total_ms"
    private const val REMAINING = "sleep_remaining_ms"
    private const val AT = "sleep_at_elapsed_ms"
    private const val RUNNING = "sleep_running"
    private const val KIND_COUNTDOWN = "countdown"
    private const val KIND_END_OF_CHAPTER = "end_of_chapter"

    fun toBundle(state: SleepTimerState): Bundle = Bundle().apply {
        when (state) {
            SleepTimerState.Off -> Unit
            SleepTimerState.EndOfChapter -> putString(KIND, KIND_END_OF_CHAPTER)
            is SleepTimerState.Countdown -> {
                putString(KIND, KIND_COUNTDOWN)
                putLong(TOTAL, state.totalMs)
                putLong(REMAINING, state.remainingMs)
                putLong(AT, state.atElapsedMs)
                putBoolean(RUNNING, state.running)
            }
        }
    }

    fun fromBundle(extras: Bundle): SleepTimerState = when (extras.getString(KIND)) {
        KIND_END_OF_CHAPTER -> SleepTimerState.EndOfChapter
        KIND_COUNTDOWN -> SleepTimerState.Countdown(
            totalMs = extras.getLong(TOTAL),
            remainingMs = extras.getLong(REMAINING),
            atElapsedMs = extras.getLong(AT),
            running = extras.getBoolean(RUNNING),
        )
        else -> SleepTimerState.Off
    }
}

/**
 * The service's current sleep-timer state inside this process, for the Quick Settings tile
 * (which must not start the playback service just to draw itself). Off when no service runs.
 */
object SleepTimerStatus {
    private val _state = kotlinx.coroutines.flow.MutableStateFlow<SleepTimerState>(SleepTimerState.Off)
    val state: kotlinx.coroutines.flow.StateFlow<SleepTimerState> = _state

    internal fun update(state: SleepTimerState) {
        _state.value = state
    }
}

/** Other custom session commands handled by the playback service. */
internal object ServiceCommands {
    /** Bookmark at the current position (notification / lock screen button). */
    const val ADD_BOOKMARK = "com.audio.nplayer.ADD_BOOKMARK"

    val commands: List<SessionCommand> = listOf(ADD_BOOKMARK).map { SessionCommand(it, Bundle.EMPTY) }
}

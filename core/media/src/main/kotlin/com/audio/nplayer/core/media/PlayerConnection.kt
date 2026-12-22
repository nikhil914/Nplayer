package com.audio.nplayer.core.media

import com.audio.nplayer.core.model.NowPlaying
import com.audio.nplayer.core.model.SeekJump
import com.audio.nplayer.core.model.SleepTimerState
import com.audio.nplayer.core.model.SpeedScope
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The only door from UI to playback, backed by a Media3 MediaController.
 * UI never touches ExoPlayer directly.
 */
interface PlayerConnection {
    /** null when nothing is loaded (mini player hidden). Ticks while playing and subscribed. */
    val nowPlaying: StateFlow<NowPlaying?>

    /** The service's sleep timer; [SleepTimerState.Countdown] is a snapshot the UI ticks down itself. */
    val sleepTimer: StateFlow<SleepTimerState>

    /** Large jumps (> 1 min) made through [seekToGlobal], for the "Jumped to … — Undo" snackbar. */
    val seekJumps: SharedFlow<SeekJump>

    /**
     * Plays [bookId]. With [startGlobalMs] (chapter or bookmark tap) playback starts there,
     * otherwise from the saved position. If the book is already loaded it just seeks/resumes.
     */
    fun playBook(bookId: Long, startGlobalMs: Long? = null)
    fun playPause()

    /** Plays the best match for a spoken/typed [query]; a blank query resumes the last book. */
    fun playFromSearch(query: String)

    /** Resumes whatever is loaded, or the last played book. */
    fun resume()
    fun skipBack()
    fun skipForward()

    /** Seeks on the book's global timeline. Jumps > 1 min are recorded for undo unless [recordJump] is false. */
    fun seekToGlobal(globalMs: Long, recordJump: Boolean = true)
    fun undoJump(jump: SeekJump)
    fun skipToNextChapter()

    /** Restarts the chapter if more than 3 s in, otherwise goes to the previous one. */
    fun skipToPreviousChapter()

    fun setSpeed(speed: Float, scope: SpeedScope)

    /** Pause after [minutes] of listening (the countdown stops while paused). */
    fun setSleepTimer(minutes: Int)
    fun setSleepTimerEndOfChapter()
    fun cancelSleepTimer()
    /** Restart a running timer from its full duration (same as shaking the phone). */
    fun extendSleepTimer()
    /** "Still listening": [minutes] more on a running timer (or one that fired moments ago). */
    fun addSleepMinutes(minutes: Int = SleepTimerSession.STILL_LISTENING_MINUTES) {}

    /** "Start again" for a finished book: position back to 0, status in progress, play. */
    fun restartBook(bookId: Long)

    /** "Repeat chapter" (⋮ menu): loops the current chapter. */
    fun setRepeatChapter(enabled: Boolean)

    /** Bookmark at the current position (title defaults to the chapter name). */
    fun addBookmark(note: String? = null)
}

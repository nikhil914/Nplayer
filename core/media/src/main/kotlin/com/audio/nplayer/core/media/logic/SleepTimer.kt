package com.audio.nplayer.core.media.logic

import com.audio.nplayer.core.model.SleepTimerState
import com.audio.nplayer.core.model.SleepTimerState.Companion.FADE_MS

/** What the service should do after a [SleepTimer.tick]. */
data class SleepDecision(
    val volume: Float,
    val pause: Boolean,
    /** After pausing at a chapter end, park exactly on the boundary so resume starts the next chapter. */
    val seekToGlobalMs: Long? = null,
) {
    companion object {
        val NONE = SleepDecision(volume = 1f, pause = false)
    }
}

/**
 * Sleep-timer rules, free of Android so they can be unit-tested with a fake clock.
 *
 * - A minutes timer counts down only while playing (pausing freezes it).
 * - "End of chapter" pauses when playback crosses the end of the chapter that was current
 *   when it was set (re-armed when the user seeks elsewhere).
 * - Optional fade: volume falls linearly over the last [FADE_MS] of listening time.
 * - "+10 min": adds time to whatever is left; also resumes within [GRACE_MS] after it fired.
 * - Shake: restarts a running timer; within [GRACE_MS] after it fired, restarts it and resumes.
 */
class SleepTimer(private val clock: () -> Long) {

    private sealed interface Mode {
        data class Minutes(val totalMs: Long) : Mode
        data object EndOfChapter : Mode
    }

    private var mode: Mode? = null
    private var remainingMs = 0L
    private var lastTickAt: Long? = null
    private var chapterEndMs: Long? = null
    private var firedAt: Long? = null
    private var lastMode: Mode? = null

    /** Snapshot for the UI; [running] mirrors whether audio is playing. */
    fun state(running: Boolean): SleepTimerState = when (val m = mode) {
        null -> SleepTimerState.Off
        is Mode.Minutes -> SleepTimerState.Countdown(m.totalMs, remainingMs, clock(), running)
        Mode.EndOfChapter -> SleepTimerState.EndOfChapter
    }

    val isActive: Boolean get() = mode != null

    fun startMinutes(minutes: Int) {
        require(minutes > 0)
        start(Mode.Minutes(minutes * 60_000L))
    }

    /** [currentChapterEndMs]: global end of the chapter playing now (null = end of book/file). */
    fun startEndOfChapter(currentChapterEndMs: Long?) {
        start(Mode.EndOfChapter)
        chapterEndMs = currentChapterEndMs
    }

    fun cancel() {
        mode = null
        firedAt = null
        lastTickAt = null
    }

    /** The user moved to another chapter: "end of chapter" now means that one. */
    fun rearmChapter(currentChapterEndMs: Long?) {
        if (mode == Mode.EndOfChapter) chapterEndMs = currentChapterEndMs
    }

    /** Freezes/unfreezes the countdown. Call on every play/pause change. */
    fun onPlayingChanged(isPlaying: Boolean) {
        if (!isPlaying) consumeElapsed()
        lastTickAt = if (isPlaying) clock() else null
    }

    /**
     * Shake / "extend". Restarts a running timer; returns true if playback should resume
     * because the timer fired less than [GRACE_MS] ago.
     */
    fun extend(): Boolean {
        val fired = firedAt
        return when {
            mode != null -> {
                restart(mode!!)
                false
            }
            fired != null && clock() - fired <= GRACE_MS -> {
                lastMode?.let(::restart)
                true
            }
            else -> false
        }
    }

    /**
     * "Still listening": gives the listener [minutes] more. "End of chapter" becomes a minutes timer.
     * Returns true if playback should resume because the timer fired less than [GRACE_MS] ago.
     */
    fun addMinutes(minutes: Int): Boolean {
        require(minutes > 0)
        val added = minutes * 60_000L
        val fired = firedAt
        return when (val m = mode) {
            is Mode.Minutes -> {
                if (lastTickAt != null) consumeElapsed()
                remainingMs += added
                if (remainingMs > m.totalMs) mode = Mode.Minutes(remainingMs)
                false
            }
            Mode.EndOfChapter -> {
                start(Mode.Minutes(added))
                false
            }
            null -> {
                val resume = fired != null && clock() - fired <= GRACE_MS
                if (resume) start(Mode.Minutes(added))
                resume
            }
        }
    }

    /**
     * Call regularly while playing. [globalMs] is the book position, [speed] the playback
     * speed (listening time = media time / speed).
     */
    fun tick(globalMs: Long, speed: Float, fadeEnabled: Boolean): SleepDecision {
        val m = mode ?: return SleepDecision.NONE
        val left = when (m) {
            is Mode.Minutes -> {
                consumeElapsed()
                remainingMs
            }
            Mode.EndOfChapter -> chapterEndMs?.let { ((it - globalMs) / speed.coerceAtLeast(0.1f)).toLong() } ?: Long.MAX_VALUE
        }
        if (left <= 0) return fire()
        val volume = if (fadeEnabled && left < FADE_MS) (left.toFloat() / FADE_MS).coerceIn(MIN_FADE_VOLUME, 1f) else 1f
        return SleepDecision(volume, pause = false)
    }

    /** The book/file ended on its own: an end-of-chapter timer is satisfied. */
    fun onPlaybackEnded() {
        if (mode == Mode.EndOfChapter) fire()
    }

    private fun fire(): SleepDecision {
        val seek = chapterEndMs.takeIf { mode == Mode.EndOfChapter }
        lastMode = mode
        mode = null
        lastTickAt = null
        firedAt = clock()
        return SleepDecision(volume = 1f, pause = true, seekToGlobalMs = seek)
    }

    private fun start(m: Mode) {
        firedAt = null
        restart(m)
    }

    private fun restart(m: Mode) {
        mode = m
        lastMode = m
        if (m is Mode.Minutes) remainingMs = m.totalMs
        lastTickAt = clock()
    }

    private fun consumeElapsed() {
        val since = lastTickAt ?: return
        val now = clock()
        remainingMs = (remainingMs - (now - since)).coerceAtLeast(0)
        lastTickAt = now
    }

    companion object {
        /** Shaking within this time after the timer paused playback resumes it. */
        const val GRACE_MS = 60_000L
        private const val MIN_FADE_VOLUME = 0.05f
    }
}

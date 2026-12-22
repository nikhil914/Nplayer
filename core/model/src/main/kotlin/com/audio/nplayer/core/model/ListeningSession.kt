package com.audio.nplayer.core.model

/** One continuous listening stretch, used for stats (today / week / streak). */
data class ListeningSession(
    val id: Long,
    val bookId: Long,
    val startedAt: Long,
    val endedAt: Long,
    val listenedMs: Long,
    val silenceSkippedMs: Long = 0,
    /** Book position at the start and end; null for sessions recorded before positions were kept. */
    val startPositionMs: Long? = null,
    val endPositionMs: Long? = null,
)

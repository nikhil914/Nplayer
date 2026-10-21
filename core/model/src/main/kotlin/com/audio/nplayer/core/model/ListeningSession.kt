package com.audio.nplayer.core.model

/** One continuous listening stretch, used for stats (today / week / streak). */
data class ListeningSession(
    val id: Long,
    val bookId: Long,
    val startedAt: Long,
    val endedAt: Long,
    val listenedMs: Long,
    val silenceSkippedMs: Long = 0,
)

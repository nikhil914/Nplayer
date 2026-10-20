package com.audio.nplayer.core.model

/** A large jump (> 1 min) recorded so the user can undo it. Last 20 kept per book. */
data class SeekHistoryEntry(
    val id: Long,
    val bookId: Long,
    val fromGlobalMs: Long,
    val toGlobalMs: Long,
    val createdAt: Long,
)

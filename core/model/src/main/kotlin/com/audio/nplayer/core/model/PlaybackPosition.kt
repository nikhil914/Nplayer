package com.audio.nplayer.core.model

/** Last known position for a book — one row per book. */
data class PlaybackPosition(
    val bookId: Long,
    val fileId: Long,
    val positionMs: Long,
    val globalPositionMs: Long,
    val updatedAt: Long,
)

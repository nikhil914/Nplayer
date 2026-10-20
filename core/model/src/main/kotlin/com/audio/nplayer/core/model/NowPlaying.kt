package com.audio.nplayer.core.model

/** Snapshot of the current playback, as exposed to the UI by PlayerConnection. */
data class NowPlaying(
    val bookId: Long,
    val bookTitle: String,
    val author: String?,
    val chapterTitle: String?,
    val chapterIndex: Int,
    val chapterCount: Int,
    val coverUri: String?,
    val isPlaying: Boolean,
    val globalPositionMs: Long,
    val totalDurationMs: Long,
    val speed: Float,
)

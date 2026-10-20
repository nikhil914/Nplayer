package com.audio.nplayer.core.model

/** Snapshot of the current playback, as exposed to the UI by PlayerConnection. */
data class NowPlaying(
    val bookId: Long,
    val bookTitle: String,
    val author: String?,
    /** Current chapter (embedded or file-based). */
    val chapterTitle: String?,
    val chapterIndex: Int,
    val chapterCount: Int,
    val coverUri: String?,
    val isPlaying: Boolean,
    val globalPositionMs: Long,
    val totalDurationMs: Long,
    val speed: Float,
    /** Playback reached the end of the book. */
    val isEnded: Boolean = false,
    /** "Repeat chapter" is on. */
    val repeatChapter: Boolean = false,
)

/** A recorded jump of more than a minute, offered for undo. */
data class SeekJump(val bookId: Long, val fromGlobalMs: Long, val toGlobalMs: Long)

enum class SpeedScope {
    /** Override for the current book only. */
    THIS_BOOK,
    /** New global default; clears the current book's override. */
    DEFAULT,
}

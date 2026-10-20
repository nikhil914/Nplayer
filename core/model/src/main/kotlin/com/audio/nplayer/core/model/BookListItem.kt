package com.audio.nplayer.core.model

/** A book plus what list rows need: listening progress on the global timeline. */
data class BookListItem(
    val book: Book,
    val globalPositionMs: Long,
) {
    val progress: Float
        get() = if (book.totalDurationMs <= 0) 0f else (globalPositionMs.toFloat() / book.totalDurationMs).coerceIn(0f, 1f)

    val remainingMs: Long
        get() = (book.totalDurationMs - globalPositionMs).coerceAtLeast(0)
}

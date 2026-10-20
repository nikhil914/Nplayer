package com.audio.nplayer.core.model

/** A navigable chapter: either embedded (M4B/ID3 CHAP) or one whole file. */
data class Chapter(
    val id: Long,
    val bookId: Long,
    val fileId: Long,
    val title: String,
    val startMsInFile: Long,
    val durationMs: Long,
    /** Start on the book's global timeline (all files concatenated). */
    val globalStartMs: Long,
) {
    val globalEndMs: Long get() = globalStartMs + durationMs
}

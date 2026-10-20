package com.audio.nplayer.core.model

data class BookFile(
    val id: Long,
    val bookId: Long,
    val uri: String,
    val displayName: String,
    /** Position in natural-sort order inside the book. */
    val index: Int,
    val durationMs: Long,
    val size: Long,
    val lastModified: Long,
    val mimeType: String?,
)

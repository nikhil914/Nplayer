package com.audio.nplayer.core.media

import android.os.Bundle

/** Media IDs and MediaItem extras shared by the service and the controller side. */
object MediaIds {
    const val ROOT = "root"
    private const val BOOK_PREFIX = "book:"
    private const val FILE_PREFIX = "file:"

    fun book(bookId: Long) = "$BOOK_PREFIX$bookId"
    fun file(bookId: Long, fileId: Long) = "$FILE_PREFIX$bookId:$fileId"

    fun bookIdOf(mediaId: String): Long? = when {
        mediaId.startsWith(BOOK_PREFIX) -> mediaId.removePrefix(BOOK_PREFIX).toLongOrNull()
        mediaId.startsWith(FILE_PREFIX) -> mediaId.removePrefix(FILE_PREFIX).substringBefore(':').toLongOrNull()
        else -> null
    }
}

/** Keys in MediaMetadata.extras of every file item. */
object MediaExtras {
    const val BOOK_ID = "chapter.book_id"
    const val FILE_ID = "chapter.file_id"
    /** Global start of this file on the book timeline. */
    const val FILE_START_MS = "chapter.file_start_ms"
    const val BOOK_DURATION_MS = "chapter.book_duration_ms"
    /** When the saved position was written (auto-rewind after a long break, even across restarts). */
    const val SAVED_AT = "chapter.saved_at"
    /** Request extra: start this book at a global position instead of its saved one. */
    const val START_GLOBAL_MS = "chapter.start_global_ms"

    fun Bundle?.bookId(): Long? = this?.getLong(BOOK_ID, -1)?.takeIf { it >= 0 }
    fun Bundle?.fileId(): Long? = this?.getLong(FILE_ID, -1)?.takeIf { it >= 0 }
    fun Bundle?.fileStartMs(): Long = this?.getLong(FILE_START_MS, 0) ?: 0
    fun Bundle?.bookDurationMs(): Long = this?.getLong(BOOK_DURATION_MS, 0) ?: 0
    fun Bundle?.savedAt(): Long? = this?.getLong(SAVED_AT, -1)?.takeIf { it > 0 }
    fun Bundle?.startGlobalMs(): Long? = this?.getLong(START_GLOBAL_MS, -1)?.takeIf { it >= 0 }
}

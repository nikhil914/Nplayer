package com.audio.nplayer.core.media.logic

import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.indexAtGlobal

/** Previous/Next on chapters (embedded or file-based), on the book's global timeline. */
object ChapterNavigation {

    const val RESTART_THRESHOLD_MS = 3_000L

    /** Global start of the next chapter, or null at the last chapter. */
    fun nextTarget(chapters: List<Chapter>, globalMs: Long): Long? {
        val i = chapters.indexAtGlobal(globalMs)
        return chapters.getOrNull(i + 1)?.globalStartMs
    }

    /** More than 3 s into the chapter → restart it; otherwise → previous chapter (or start of the first). */
    fun previousTarget(chapters: List<Chapter>, globalMs: Long): Long {
        val i = chapters.indexAtGlobal(globalMs)
        if (i < 0) return 0
        val current = chapters[i]
        return if (globalMs - current.globalStartMs > RESTART_THRESHOLD_MS || i == 0) {
            current.globalStartMs
        } else {
            chapters[i - 1].globalStartMs
        }
    }
}

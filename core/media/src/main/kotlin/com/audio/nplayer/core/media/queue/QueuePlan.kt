package com.audio.nplayer.core.media.queue

import com.audio.nplayer.core.model.BookTimeline

/** Where playback of a book should start, resolved from its saved position. */
data class StartPoint(val fileIndex: Int, val positionMs: Long)

object QueuePlan {

    /**
     * Prefers the saved file (by id) + in-file offset, so restoring lands exactly where the
     * user stopped even if earlier files changed duration. Falls back to the saved global
     * position, then to the start of the book.
     */
    fun startPoint(
        fileIds: List<Long>,
        fileDurationsMs: List<Long>,
        savedFileId: Long?,
        savedPositionMs: Long?,
        savedGlobalMs: Long?,
    ): StartPoint {
        if (fileIds.isEmpty()) return StartPoint(0, 0)
        val byId = savedFileId?.let { fileIds.indexOf(it) } ?: -1
        if (byId >= 0 && savedPositionMs != null) {
            val duration = fileDurationsMs[byId]
            val pos = if (duration > 0) savedPositionMs.coerceIn(0, duration) else savedPositionMs.coerceAtLeast(0)
            return StartPoint(byId, pos)
        }
        if (savedGlobalMs != null && savedGlobalMs > 0) {
            val p = BookTimeline(fileDurationsMs).toFilePosition(savedGlobalMs)
            return StartPoint(p.fileIndex, p.positionMs)
        }
        return StartPoint(0, 0)
    }

    /** Global start of each file, for MediaItem extras (global position = start + in-file position). */
    fun fileStarts(fileDurationsMs: List<Long>): List<Long> = BookTimeline(fileDurationsMs).fileStartsMs.toList()
}

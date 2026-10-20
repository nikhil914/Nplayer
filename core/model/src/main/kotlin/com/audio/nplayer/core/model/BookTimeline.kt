package com.audio.nplayer.core.model

/**
 * Maps between a book's global timeline (all files concatenated, in order) and
 * (file, position-in-file). Progress bars, remaining time and chapters all use global time.
 *
 * @param fileDurationsMs duration of each file, in playback order.
 */
class BookTimeline(fileDurationsMs: List<Long>) {

    /** Global start of each file. */
    val fileStartsMs: LongArray
    val totalDurationMs: Long
    val fileCount: Int = fileDurationsMs.size

    init {
        val starts = LongArray(fileDurationsMs.size)
        var acc = 0L
        fileDurationsMs.forEachIndexed { i, d ->
            starts[i] = acc
            acc += d.coerceAtLeast(0)
        }
        fileStartsMs = starts
        totalDurationMs = acc
    }

    fun toGlobal(fileIndex: Int, positionInFileMs: Long): Long {
        require(fileIndex in 0 until fileCount) { "fileIndex $fileIndex out of 0..<$fileCount" }
        val fileEnd = fileStartsMs[fileIndex] + fileDuration(fileIndex)
        return (fileStartsMs[fileIndex] + positionInFileMs.coerceAtLeast(0)).coerceAtMost(fileEnd)
    }

    /** Global position → (file index, offset in that file). Clamped to the book's bounds. */
    fun toFilePosition(globalMs: Long): FilePosition {
        require(fileCount > 0) { "empty timeline" }
        val clamped = globalMs.coerceIn(0, totalDurationMs)
        var lo = 0
        var hi = fileCount - 1
        // Last file whose start <= clamped (skips zero-length files at the same start).
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (fileStartsMs[mid] <= clamped) lo = mid else hi = mid - 1
        }
        // At the exact end of the book, stay in the last file.
        return FilePosition(lo, clamped - fileStartsMs[lo])
    }

    fun fileDuration(index: Int): Long =
        (if (index == fileCount - 1) totalDurationMs else fileStartsMs[index + 1]) - fileStartsMs[index]

    data class FilePosition(val fileIndex: Int, val positionMs: Long)
}

/** Index of the chapter containing [globalMs] in a list sorted by [Chapter.globalStartMs]; -1 if empty. */
fun List<Chapter>.indexAtGlobal(globalMs: Long): Int {
    if (isEmpty()) return -1
    var lo = 0
    var hi = lastIndex
    while (lo < hi) {
        val mid = (lo + hi + 1) ushr 1
        if (this[mid].globalStartMs <= globalMs) lo = mid else hi = mid - 1
    }
    return lo
}

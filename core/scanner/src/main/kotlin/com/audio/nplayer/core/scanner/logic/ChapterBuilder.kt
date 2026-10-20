package com.audio.nplayer.core.scanner.logic

/** A chapter as reported inside one file (milliseconds, file-relative). */
data class RawChapter(val startMs: Long, val endMs: Long?, val title: String?)

data class FileChapterInput(
    val fileId: Long,
    val durationMs: Long,
    /** Embedded chapters (M4B chapter track / ID3 CHAP). Empty → the file is one chapter. */
    val embedded: List<RawChapter>,
    /** Title when the whole file is a chapter (ID3 title or cleaned file name). */
    val fileTitle: String,
)

data class ChapterDraft(
    val fileId: Long,
    val title: String,
    val startMsInFile: Long,
    val durationMs: Long,
    val globalStartMs: Long,
)

/**
 * Builds the book's chapter list on the global timeline:
 * (1) embedded chapters where a file has them, (2) otherwise one chapter per file.
 */
object ChapterBuilder {

    fun build(files: List<FileChapterInput>, untitled: (Int) -> String): List<ChapterDraft> {
        val out = mutableListOf<ChapterDraft>()
        var fileStart = 0L
        for (file in files) {
            val chapters = normalize(file.embedded, file.durationMs)
            if (chapters.isEmpty()) {
                out += ChapterDraft(file.fileId, file.fileTitle, 0, file.durationMs, fileStart)
            } else {
                chapters.forEachIndexed { i, c ->
                    val end = chapters.getOrNull(i + 1)?.startMs ?: chapterEnd(c, file.durationMs)
                    val title = NameCleaner.meaningful(c.title) ?: untitled(out.size + 1)
                    out += ChapterDraft(file.fileId, title, c.startMs, (end - c.startMs).coerceAtLeast(0), fileStart + c.startMs)
                }
            }
            fileStart += file.durationMs.coerceAtLeast(0)
        }
        return out
    }

    /** Sorted, de-duplicated, inside the file; the first chapter is pulled to 0 so nothing is unreachable. */
    private fun normalize(raw: List<RawChapter>, durationMs: Long): List<RawChapter> {
        val inside = raw
            .filter { it.startMs >= 0 && (durationMs <= 0 || it.startMs < durationMs) }
            .sortedBy { it.startMs }
            .distinctBy { it.startMs }
        if (inside.isEmpty()) return emptyList()
        return listOf(inside.first().copy(startMs = 0)) + inside.drop(1)
    }

    private fun chapterEnd(c: RawChapter, durationMs: Long): Long = when {
        durationMs > 0 -> durationMs
        c.endMs != null && c.endMs > c.startMs -> c.endMs
        else -> c.startMs
    }
}

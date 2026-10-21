package com.audio.nplayer.core.remote

/** A book as a server describes it, already in the app's terms (milliseconds, ordered files). */
data class RemoteBook(
    /** Stable id of the book on its server (ABS item id, or the Jellyfin grouping key). */
    val key: String,
    val title: String,
    val author: String?,
    val narrator: String?,
    val series: String?,
    val seriesIndex: Float?,
    val description: String?,
    val year: Int?,
    val genre: String?,
    /** Changes whenever the server's copy changes (files, chapters, tags). */
    val version: String,
    val files: List<RemoteFile>,
    val chapters: List<RemoteChapter>,
    val coverUrl: String?,
    val progress: RemoteProgress?,
) {
    val durationMs: Long get() = files.sumOf { it.durationMs }
}

data class RemoteFile(
    /** The server's id for this file (ABS ino, Jellyfin item id). */
    val id: String,
    val name: String,
    val streamUrl: String,
    val durationMs: Long,
    val mimeType: String?,
)

/** On the book's global timeline. */
data class RemoteChapter(val title: String, val startMs: Long, val endMs: Long)

data class RemoteProgress(val globalMs: Long, val finished: Boolean, val updatedAt: Long)

/** Signed-in account details to store. */
data class RemoteLogin(
    val serverName: String,
    val userId: String,
    val userName: String,
    val token: String,
    val refreshToken: String?,
)

/** What the app tells the server about the listener's place in a book. */
data class ProgressUpdate(
    val bookKey: String,
    val files: List<RemoteFile>,
    val globalMs: Long,
    val finished: Boolean,
    val paused: Boolean,
) {
    val durationMs: Long get() = files.sumOf { it.durationMs }

    /** (file index, position inside that file). */
    fun fileAndOffset(): Pair<Int, Long> {
        var start = 0L
        files.forEachIndexed { i, f ->
            if (globalMs < start + f.durationMs || i == files.lastIndex) return i to (globalMs - start).coerceAtLeast(0)
            start += f.durationMs
        }
        return 0 to 0
    }
}

/** The parts of a series name like "The Expanse #3" or "Discworld, Book 12". */
object SeriesNames {
    private val pattern = Regex("""^(.*?)(?:,?\s*(?:#|Book\s+|Vol\.?\s*|Volume\s+)(\d+(?:\.\d+)?))\s*$""", RegexOption.IGNORE_CASE)

    fun split(raw: String?): Pair<String?, Float?> {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null to null
        val first = text.split(", ").first().takeIf { text.contains("#") } ?: text // ABS lists several "A #1, B #2"
        val m = pattern.matchEntire(first) ?: return first to null
        return m.groupValues[1].trim().ifEmpty { null } to m.groupValues[2].toFloatOrNull()
    }
}

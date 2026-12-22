package com.audio.nplayer.feature.settings.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Export file format (versioned JSON). Contains only what the user created: progress,
 * statuses, finish dates, ratings, favourites, hidden flags, per-book speed, bookmarks,
 * collections and settings.
 * Audio files and the scanned library are NOT included; books are matched on import by
 * their folder/file URI, then by title + author.
 */
@Serializable
data class Backup(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val exportedAt: Long,
    val books: List<BookBackup> = emptyList(),
    val collections: List<CollectionBackup> = emptyList(),
    val settings: SettingsBackup? = null,
) {
    companion object {
        const val FORMAT = "chapter-backup"
        const val VERSION = 1
    }
}

@Serializable
data class BookBackup(
    val rootUri: String,
    val title: String,
    val author: String? = null,
    val status: String,
    val positionMs: Long = 0,
    val lastPlayedAt: Long? = null,
    val speed: Float? = null,
    val favorite: Boolean = false,
    val hidden: Boolean = false,
    val bookmarks: List<BookmarkBackup> = emptyList(),
    /** Every time the book was finished. */
    val finishedAt: List<Long> = emptyList(),
    val rating: Int? = null,
    val reviewNote: String? = null,
)

@Serializable
data class BookmarkBackup(val positionMs: Long, val title: String? = null, val note: String? = null, val createdAt: Long)

/** Books referenced by their rootUri. */
@Serializable
data class CollectionBackup(val name: String, val books: List<String>)

@Serializable
data class SettingsBackup(
    val themeMode: String? = null,
    val trueBlack: Boolean? = null,
    val dynamicColor: Boolean? = null,
    val defaultSpeed: Float? = null,
    val skipBackMs: Long? = null,
    val skipForwardMs: Long? = null,
    val autoRewindMode: String? = null,
    val fixedRewindMs: Long? = null,
    val allowExternalStart: Boolean? = null,
    val sleepDefaultMinutes: Int? = null,
    val sleepFadeOut: Boolean? = null,
    val sleepShakeToExtend: Boolean? = null,
    val libraryTabs: List<String>? = null,
    val weeklyGoalMinutes: Int? = null,
)

/** What an import did, for the confirmation message. */
data class ImportResult(val booksMatched: Int, val booksMissing: Int, val bookmarksAdded: Int, val collectionsAdded: Int)

class BackupFormatException(message: String) : Exception(message)

object BackupCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true // newer exports stay readable
        encodeDefaults = true
    }

    fun encode(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

    fun decode(text: String): Backup {
        val backup = runCatching { json.decodeFromString(Backup.serializer(), text) }
            .getOrElse { throw BackupFormatException("Not a Chapter backup") }
        if (backup.format != Backup.FORMAT) throw BackupFormatException("Not a Chapter backup")
        if (backup.version > Backup.VERSION) throw BackupFormatException("Backup is from a newer version of the app")
        return backup
    }
}

/** Matching and position mapping, free of Android for unit tests. */
object BackupRules {
    data class LibraryBook(val id: Long, val rootUri: String, val title: String, val author: String?)
    data class FileSpan(val fileId: Long, val durationMs: Long)

    /** Same folder/file first; otherwise the same title and author (e.g. after moving the library). */
    fun match(backup: BookBackup, library: List<LibraryBook>): LibraryBook? =
        library.firstOrNull { it.rootUri == backup.rootUri }
            ?: library.firstOrNull { key(it.title, it.author) == key(backup.title, backup.author) }

    private fun key(title: String, author: String?) = title.trim().lowercase() to author?.trim()?.lowercase()

    /** Global book position → (file, position in that file); clamps to the last file. */
    fun locate(globalMs: Long, files: List<FileSpan>): Pair<Long, Long>? {
        if (files.isEmpty()) return null
        var start = 0L
        files.forEachIndexed { i, f ->
            if (globalMs < start + f.durationMs || i == files.lastIndex) return f.fileId to (globalMs - start).coerceIn(0, f.durationMs)
            start += f.durationMs
        }
        return null
    }
}

package com.audio.nplayer.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "book",
    foreignKeys = [
        ForeignKey(entity = LibraryRootEntity::class, parentColumns = ["id"], childColumns = ["library_root_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [
        Index(value = ["root_uri"], unique = true),
        Index("library_root_id"),
        Index("title"),
        Index("author"),
        Index("last_played_at"),
    ],
)
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "library_root_id") val libraryRootId: Long,
    val title: String,
    val author: String?,
    val narrator: String?,
    val series: String?,
    @ColumnInfo(name = "series_index") val seriesIndex: Float?,
    val genre: String?,
    val year: Int?,
    val description: String?,
    /** Book folder document URI, or the single file's URI. Stable identity across rescans. */
    @ColumnInfo(name = "root_uri") val rootUri: String,
    @ColumnInfo(name = "cover_uri") val coverUri: String?,
    @ColumnInfo(name = "total_duration_ms") val totalDurationMs: Long,
    @ColumnInfo(name = "added_at") val addedAt: Long,
    @ColumnInfo(name = "last_played_at") val lastPlayedAt: Long?,
    /** BookStatus name. */
    val status: String,
    @ColumnInfo(name = "playback_speed") val playbackSpeed: Float?,
    @ColumnInfo(name = "is_favorite", defaultValue = "0") val isFavorite: Boolean = false,
    @ColumnInfo(name = "is_missing", defaultValue = "0") val isMissing: Boolean = false,
    @ColumnInfo(name = "is_hidden", defaultValue = "0") val isHidden: Boolean = false,
    /** Bitmask of [EditedField] — fields the user edited; the scanner never overwrites them. */
    @ColumnInfo(name = "user_edited_fields", defaultValue = "0") val userEditedFields: Int = 0,
    /** Files skipped as corrupt/unsupported during the last scan (per-book warning). */
    @ColumnInfo(name = "skipped_files", defaultValue = "0") val skippedFiles: Int = 0,
    /** Home-server books: the server's version of the book, to skip unchanged ones on sync (v4). */
    @ColumnInfo(name = "remote_version") val remoteVersion: String? = null,
    /** The listener's own rating, 1–5 (v5). */
    val rating: Int? = null,
    /** The listener's own note about the book, written after finishing it (v5). */
    @ColumnInfo(name = "review_note") val reviewNote: String? = null,
)

object EditedField {
    const val TITLE = 1
    const val AUTHOR = 1 shl 1
    const val NARRATOR = 1 shl 2
    const val SERIES = 1 shl 3
    const val COVER = 1 shl 4
    const val GENRE = 1 shl 5
    const val YEAR = 1 shl 6
    const val DESCRIPTION = 1 shl 7
}

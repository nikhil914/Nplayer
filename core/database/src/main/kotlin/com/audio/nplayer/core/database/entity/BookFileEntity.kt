package com.audio.nplayer.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One audio file of a book. Tag columns are cached so incremental rescans can rebuild a
 * book's metadata without re-reading unchanged files.
 */
@Entity(
    tableName = "book_file",
    foreignKeys = [ForeignKey(entity = BookEntity::class, parentColumns = ["id"], childColumns = ["book_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["uri"], unique = true), Index(value = ["book_id", "file_index"])],
)
data class BookFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "book_id") val bookId: Long,
    val uri: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    /** Path relative to the book folder, e.g. "CD1/01.mp3" (used for ordering). */
    @ColumnInfo(name = "relative_path") val relativePath: String,
    @ColumnInfo(name = "file_index") val index: Int,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    val size: Long,
    @ColumnInfo(name = "last_modified") val lastModified: Long,
    @ColumnInfo(name = "mime_type") val mimeType: String?,
    @ColumnInfo(name = "tag_title") val tagTitle: String? = null,
    @ColumnInfo(name = "tag_album") val tagAlbum: String? = null,
    @ColumnInfo(name = "tag_artist") val tagArtist: String? = null,
    @ColumnInfo(name = "tag_album_artist") val tagAlbumArtist: String? = null,
    @ColumnInfo(name = "tag_composer") val tagComposer: String? = null,
    @ColumnInfo(name = "tag_genre") val tagGenre: String? = null,
    @ColumnInfo(name = "tag_year") val tagYear: Int? = null,
    @ColumnInfo(name = "tag_description") val tagDescription: String? = null,
    @ColumnInfo(name = "track_number") val trackNumber: Int? = null,
    @ColumnInfo(name = "disc_number") val discNumber: Int? = null,
    @ColumnInfo(name = "has_embedded_chapters", defaultValue = "0") val hasEmbeddedChapters: Boolean = false,
)

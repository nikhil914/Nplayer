package com.audio.nplayer.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class FileRow(
    @ColumnInfo(name = "file_id") val fileId: Long,
    @ColumnInfo(name = "book_id") val bookId: Long,
    @ColumnInfo(name = "book_title") val bookTitle: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    @ColumnInfo(name = "global_start_ms") val globalStartMs: Long,
    @ColumnInfo(name = "cover_uri") val coverUri: String?,
)

data class ChapterRow(
    @ColumnInfo(name = "book_id") val bookId: Long,
    @ColumnInfo(name = "book_title") val bookTitle: String,
    val title: String,
    @ColumnInfo(name = "global_start_ms") val globalStartMs: Long,
)

/** Read-only queries for the Files tab and chapter search. */
@Dao
interface LibraryBrowseDao {
    /** Every file of every visible book, with its global start (sum of earlier files in the book). */
    @Query(
        """
        SELECT f.id AS file_id, f.book_id, b.title AS book_title, f.display_name, f.duration_ms, b.cover_uri,
            (SELECT COALESCE(SUM(p.duration_ms), 0) FROM book_file p WHERE p.book_id = f.book_id AND p.file_index < f.file_index) AS global_start_ms
        FROM book_file f JOIN book b ON b.id = f.book_id
        WHERE b.is_hidden = 0 AND b.is_missing = 0
        ORDER BY b.title COLLATE NOCASE, f.file_index
        """,
    )
    fun observeFiles(): Flow<List<FileRow>>

    @Query(
        """
        SELECT c.book_id, b.title AS book_title, c.title, c.global_start_ms
        FROM chapter c JOIN book b ON b.id = c.book_id
        WHERE b.is_hidden = 0 AND c.title LIKE '%' || :query || '%'
        ORDER BY b.title COLLATE NOCASE, c.global_start_ms LIMIT :limit
        """,
    )
    suspend fun searchChapters(query: String, limit: Int): List<ChapterRow>
}

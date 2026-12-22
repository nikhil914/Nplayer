package com.audio.nplayer.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.audio.nplayer.core.database.entity.BookEntity
import com.audio.nplayer.core.database.entity.BookFinishEntity
import kotlinx.coroutines.flow.Flow

data class BookWithPosition(
    @Embedded val book: BookEntity,
    @ColumnInfo(name = "position_ms") val globalPositionMs: Long,
)

@Dao
interface BookDao {
    @Query(
        """
        SELECT book.*, COALESCE(pp.global_position_ms, 0) AS position_ms
        FROM book LEFT JOIN playback_position pp ON pp.book_id = book.id
        WHERE book.is_hidden = 0
        ORDER BY book.title COLLATE NOCASE, book.id
        """,
    )
    fun observeBooksWithPosition(): Flow<List<BookWithPosition>>

    @Query("SELECT * FROM book WHERE id = :id")
    fun observeBook(id: Long): Flow<BookEntity?>

    @Query("SELECT * FROM book WHERE id = :id")
    suspend fun getById(id: Long): BookEntity?

    /** Most recently played book that is still on disk (playback resumption, restore on start). */
    @Query("SELECT * FROM book WHERE last_played_at IS NOT NULL AND is_missing = 0 ORDER BY last_played_at DESC LIMIT 1")
    suspend fun getLastPlayed(): BookEntity?

    /** Online lookup: fills in what the user picked; null keeps the current value. */
    @Query(
        """
        UPDATE book SET cover_uri = COALESCE(:coverUri, cover_uri), description = COALESCE(:description, description),
            year = COALESCE(:year, year), genre = COALESCE(:genre, genre), user_edited_fields = user_edited_fields | :editedMask
        WHERE id = :id
        """,
    )
    suspend fun applyLookup(id: Long, coverUri: String?, description: String?, year: Int?, genre: String?, editedMask: Int)

    @Query("UPDATE book SET remote_version = :version WHERE id = :id")
    suspend fun setVersion(id: Long, version: String?)

    @Query("UPDATE book SET last_played_at = :at WHERE id = :id AND (last_played_at IS NULL OR last_played_at < :at)")
    suspend fun setLastPlayedIfOlder(id: Long, at: Long)

    /** The next book of the same series by series index (finished books are skipped). */
    @Query(
        """
        SELECT b.* FROM book b, book cur
        WHERE cur.id = :id AND b.id != cur.id
            AND cur.series IS NOT NULL AND cur.series_index IS NOT NULL
            AND b.series = cur.series COLLATE NOCASE AND b.series_index > cur.series_index
            AND b.is_hidden = 0 AND b.is_missing = 0 AND b.status != 'FINISHED'
        ORDER BY b.series_index LIMIT 1
        """,
    )
    suspend fun nextInSeries(id: Long): BookEntity?

    @Query("SELECT * FROM book WHERE is_hidden = 0 AND is_missing = 0 ORDER BY last_played_at IS NULL, last_played_at DESC, title COLLATE NOCASE")
    suspend fun getPlayable(): List<BookEntity>

    /** Playback started: stamp last-played and move NOT_STARTED → IN_PROGRESS. */
    @Query(
        """
        UPDATE book SET last_played_at = :now,
            status = CASE WHEN status = 'NOT_STARTED' THEN 'IN_PROGRESS' ELSE status END
        WHERE id = :id
        """,
    )
    suspend fun markPlayed(id: Long, now: Long)

    @Query("UPDATE book SET is_favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE book SET is_hidden = :hidden WHERE id IN (:ids)")
    suspend fun setHidden(ids: List<Long>, hidden: Boolean)

    @Query("UPDATE book SET status = :status WHERE id IN (:ids)")
    suspend fun setStatuses(ids: List<Long>, status: String)

    /** Finished now: one finish row per book that wasn't finished already, then the status. */
    @Transaction
    suspend fun markFinished(ids: List<Long>, at: Long) {
        addFinishes(ids, at)
        setStatuses(ids, "FINISHED")
    }

    /** Undoes a mistaken finish: its date goes too. Books that aren't finished keep their history. */
    @Transaction
    suspend fun markUnfinished(ids: List<Long>) {
        deleteLatestFinishes(ids)
        setStatuses(ids, "IN_PROGRESS")
    }

    @Query("INSERT INTO book_finish (book_id, finished_at) SELECT id, :at FROM book WHERE id IN (:ids) AND status != 'FINISHED'")
    suspend fun addFinishes(ids: List<Long>, at: Long)

    @Query(
        """
        DELETE FROM book_finish WHERE id IN (
            SELECT MAX(f.id) FROM book_finish f JOIN book b ON b.id = f.book_id
            WHERE b.id IN (:ids) AND b.status = 'FINISHED' GROUP BY f.book_id
        )
        """,
    )
    suspend fun deleteLatestFinishes(ids: List<Long>)

    @Query("SELECT * FROM book_finish WHERE book_id = :bookId ORDER BY finished_at")
    fun observeFinishes(bookId: Long): Flow<List<BookFinishEntity>>

    @Query("SELECT * FROM book_finish ORDER BY finished_at")
    suspend fun getAllFinishes(): List<BookFinishEntity>

    @Insert
    suspend fun insertFinish(finish: BookFinishEntity): Long

    @Query("UPDATE book SET rating = :rating WHERE id = :id")
    suspend fun setRating(id: Long, rating: Int?)

    @Query("UPDATE book SET review_note = :note WHERE id = :id")
    suspend fun setReviewNote(id: Long, note: String?)

    @Query("DELETE FROM book WHERE id IN (:ids)")
    suspend fun delete(ids: List<Long>)

    @Query("SELECT * FROM book")
    suspend fun getAll(): List<BookEntity>

    /** Import: restores the user-owned state of a book. */
    @Query(
        """
        UPDATE book SET status = :status, is_favorite = :favorite, is_hidden = :hidden,
            playback_speed = :speed, last_played_at = MAX(COALESCE(last_played_at, 0), COALESCE(:lastPlayedAt, 0))
        WHERE id = :id
        """,
    )
    suspend fun restoreUserState(id: Long, status: String, favorite: Boolean, hidden: Boolean, speed: Float?, lastPlayedAt: Long?)

    @Query("SELECT * FROM book WHERE is_hidden = 1 ORDER BY title COLLATE NOCASE")
    fun observeHidden(): Flow<List<BookEntity>>

    /** User edits; [editedMask] fields are protected from future scans. */
    @Query(
        """
        UPDATE book SET title = :title, author = :author, narrator = :narrator, series = :series,
            series_index = :seriesIndex, cover_uri = :coverUri,
            user_edited_fields = user_edited_fields | :editedMask
        WHERE id = :id
        """,
    )
    suspend fun updateDetails(
        id: Long, title: String, author: String?, narrator: String?, series: String?, seriesIndex: Float?,
        coverUri: String?, editedMask: Int,
    )

    @Query("UPDATE playback_position SET position_ms = 0, global_position_ms = 0 WHERE book_id IN (:ids)")
    suspend fun zeroPositions(ids: List<Long>)

    @Query("UPDATE book SET playback_speed = :speed WHERE id = :id")
    suspend fun setSpeed(id: Long, speed: Float?)

    @Query("UPDATE book SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: String)

    @Query("SELECT * FROM book WHERE library_root_id = :rootId")
    suspend fun getForRoot(rootId: Long): List<BookEntity>

    @Query("SELECT * FROM book WHERE root_uri = :rootUri")
    suspend fun getByRootUri(rootUri: String): BookEntity?

    @Insert
    suspend fun insert(book: BookEntity): Long

    @Update
    suspend fun update(book: BookEntity)

    @Query("UPDATE book SET is_missing = :missing WHERE id IN (:ids)")
    suspend fun setMissing(ids: List<Long>, missing: Boolean)

    @Query("UPDATE book SET is_missing = :missing WHERE library_root_id = :rootId")
    suspend fun setMissingForRoot(rootId: Long, missing: Boolean)

    @Query("SELECT cover_uri FROM book WHERE cover_uri IS NOT NULL")
    suspend fun getAllCoverUris(): List<String>

    @Query("SELECT COUNT(*) FROM book")
    fun observeCount(): Flow<Int>
}

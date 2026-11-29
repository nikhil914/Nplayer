package com.audio.nplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.audio.nplayer.core.database.entity.BookmarkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmark WHERE book_id = :bookId ORDER BY global_position_ms")
    fun observeForBook(bookId: Long): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmark ORDER BY book_id, global_position_ms")
    suspend fun getAll(): List<BookmarkEntity>

    /** Every bookmark, newest first (Bookmarks & notes, Home › Recent bookmarks). */
    @Query("SELECT * FROM bookmark ORDER BY created_at DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Insert
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Query("UPDATE bookmark SET title = :title, note = :note WHERE id = :id")
    suspend fun update(id: Long, title: String?, note: String?)

    @Query("DELETE FROM bookmark WHERE id = :id")
    suspend fun delete(id: Long)
}

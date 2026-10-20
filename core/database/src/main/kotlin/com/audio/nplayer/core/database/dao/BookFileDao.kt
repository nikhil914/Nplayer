package com.audio.nplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.audio.nplayer.core.database.entity.BookFileEntity

@Dao
interface BookFileDao {
    @Query("SELECT * FROM book_file WHERE book_id = :bookId ORDER BY file_index")
    suspend fun getForBook(bookId: Long): List<BookFileEntity>

    /** Returns the new row ids, in input order. */
    @Insert
    suspend fun insertAll(files: List<BookFileEntity>): List<Long>

    @Update
    suspend fun updateAll(files: List<BookFileEntity>)

    @Query("DELETE FROM book_file WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}

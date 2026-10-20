package com.audio.nplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.audio.nplayer.core.database.entity.ChapterEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChapterDao {
    @Query("SELECT * FROM chapter WHERE book_id = :bookId ORDER BY global_start_ms")
    suspend fun getForBook(bookId: Long): List<ChapterEntity>

    @Query("SELECT * FROM chapter WHERE book_id = :bookId ORDER BY global_start_ms")
    fun observeForBook(bookId: Long): Flow<List<ChapterEntity>>

    @Query("DELETE FROM chapter WHERE book_id = :bookId")
    suspend fun deleteForBook(bookId: Long)

    @Insert
    suspend fun insertAll(chapters: List<ChapterEntity>)
}

package com.audio.nplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.audio.nplayer.core.database.entity.ListeningSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ListeningSessionDao {
    @Insert
    suspend fun insert(session: ListeningSessionEntity): Long

    @Query("SELECT * FROM listening_session ORDER BY started_at")
    fun observeAll(): Flow<List<ListeningSessionEntity>>

    @Query("SELECT * FROM listening_session WHERE book_id = :bookId ORDER BY started_at")
    fun observeForBook(bookId: Long): Flow<List<ListeningSessionEntity>>

    @Query("SELECT * FROM listening_session ORDER BY started_at")
    suspend fun getAll(): List<ListeningSessionEntity>
}

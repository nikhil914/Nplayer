package com.audio.nplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.audio.nplayer.core.database.entity.SleepStopEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepStopDao {
    @Upsert
    suspend fun upsert(stop: SleepStopEntity)

    @Query("SELECT * FROM sleep_stop ORDER BY stopped_at DESC")
    fun observeAll(): Flow<List<SleepStopEntity>>

    @Query("SELECT * FROM sleep_stop WHERE book_id = :bookId")
    suspend fun get(bookId: Long): SleepStopEntity?

    @Query("DELETE FROM sleep_stop WHERE book_id = :bookId")
    suspend fun delete(bookId: Long)

    /** The listener carried on after the stop, so there is nothing to go back to. */
    @Query("DELETE FROM sleep_stop WHERE book_id = :bookId AND stopped_at <= :startedAt")
    suspend fun deleteBefore(bookId: Long, startedAt: Long)
}

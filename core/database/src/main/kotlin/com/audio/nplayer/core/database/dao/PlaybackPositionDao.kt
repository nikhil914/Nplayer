package com.audio.nplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.audio.nplayer.core.database.entity.PlaybackPositionEntity

@Dao
interface PlaybackPositionDao {
    @Upsert
    suspend fun upsert(position: PlaybackPositionEntity)

    @Query("SELECT * FROM playback_position WHERE book_id = :bookId")
    suspend fun get(bookId: Long): PlaybackPositionEntity?

    @Query("SELECT * FROM playback_position")
    suspend fun getAll(): List<PlaybackPositionEntity>

    @Query("DELETE FROM playback_position WHERE book_id = :bookId")
    suspend fun delete(bookId: Long)
}

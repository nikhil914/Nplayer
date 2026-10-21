package com.audio.nplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.audio.nplayer.core.database.entity.RemoteServerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RemoteServerDao {
    @Query("SELECT * FROM remote_server ORDER BY server_name COLLATE NOCASE")
    fun observeAll(): Flow<List<RemoteServerEntity>>

    @Query("SELECT * FROM remote_server")
    suspend fun getAll(): List<RemoteServerEntity>

    @Query("SELECT * FROM remote_server WHERE id = :id")
    suspend fun get(id: Long): RemoteServerEntity?

    @Insert
    suspend fun insert(server: RemoteServerEntity): Long

    @Update
    suspend fun update(server: RemoteServerEntity)

    @Query("UPDATE remote_server SET token = :token, refresh_token = :refreshToken WHERE id = :id")
    suspend fun updateTokens(id: Long, token: String, refreshToken: String?)

    @Query("UPDATE remote_server SET last_sync_at = :at, last_error = :error WHERE id = :id")
    suspend fun setSyncResult(id: Long, at: Long, error: String?)
}

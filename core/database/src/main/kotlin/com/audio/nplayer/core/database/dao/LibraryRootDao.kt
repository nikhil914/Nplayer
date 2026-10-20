package com.audio.nplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.audio.nplayer.core.database.entity.LibraryRootEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryRootDao {
    @Query("SELECT * FROM library_root ORDER BY added_at")
    fun observeAll(): Flow<List<LibraryRootEntity>>

    @Query("SELECT * FROM library_root ORDER BY added_at")
    suspend fun getAll(): List<LibraryRootEntity>

    @Query("SELECT * FROM library_root WHERE uri = :uri")
    suspend fun getByUri(uri: String): LibraryRootEntity?

    /** Returns -1 if the root already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(root: LibraryRootEntity): Long

    @Query("DELETE FROM library_root WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE library_root SET access_lost = :lost WHERE id = :id")
    suspend fun setAccessLost(id: Long, lost: Boolean)
}

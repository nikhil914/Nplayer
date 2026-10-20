package com.audio.nplayer.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.audio.nplayer.core.database.entity.CollectionBookEntity
import com.audio.nplayer.core.database.entity.CollectionEntity
import kotlinx.coroutines.flow.Flow

data class CollectionWithCount(
    val id: Long,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "book_count") val bookCount: Int,
    @ColumnInfo(name = "cover_uri") val coverUri: String?,
)

@Dao
interface CollectionDao {
    @Query(
        """
        SELECT c.id, c.name, c.created_at, COUNT(cb.book_id) AS book_count,
            (SELECT b.cover_uri FROM collection_book x JOIN book b ON b.id = x.book_id
             WHERE x.collection_id = c.id AND b.cover_uri IS NOT NULL ORDER BY x.position LIMIT 1) AS cover_uri
        FROM collection c LEFT JOIN collection_book cb ON cb.collection_id = c.id
        GROUP BY c.id ORDER BY c.name COLLATE NOCASE
        """,
    )
    fun observeAll(): Flow<List<CollectionWithCount>>

    @Query("SELECT * FROM collection ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<CollectionEntity>

    @Query("SELECT book_id FROM collection_book WHERE collection_id = :id ORDER BY position")
    suspend fun getBookIds(id: Long): List<Long>

    @Query("SELECT book_id FROM collection_book WHERE collection_id = :id ORDER BY position")
    fun observeBookIds(id: Long): Flow<List<Long>>

    @Query("SELECT * FROM collection WHERE id = :id")
    fun observe(id: Long): Flow<CollectionEntity?>

    @Insert
    suspend fun insert(collection: CollectionEntity): Long

    @Query("UPDATE collection SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM collection WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) FROM collection_book WHERE collection_id = :id")
    suspend fun maxPosition(id: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBooks(rows: List<CollectionBookEntity>)

    @Transaction
    suspend fun addBooks(id: Long, bookIds: List<Long>, now: Long) {
        val start = maxPosition(id) + 1
        insertBooks(bookIds.mapIndexed { i, b -> CollectionBookEntity(id, b, start + i, now) })
    }

    @Query("DELETE FROM collection_book WHERE collection_id = :id AND book_id IN (:bookIds)")
    suspend fun removeBooks(id: Long, bookIds: List<Long>)
}

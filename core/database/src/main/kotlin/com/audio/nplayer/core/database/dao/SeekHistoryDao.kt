package com.audio.nplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.audio.nplayer.core.database.entity.SeekHistoryEntity

@Dao
interface SeekHistoryDao {
    @Insert
    suspend fun insert(entry: SeekHistoryEntity): Long

    @Query(
        """
        DELETE FROM seek_history WHERE book_id = :bookId AND id NOT IN
            (SELECT id FROM seek_history WHERE book_id = :bookId ORDER BY created_at DESC, id DESC LIMIT :keep)
        """,
    )
    suspend fun trim(bookId: Long, keep: Int)

    /** Records a large jump and keeps only the last [keep] per book. */
    @Transaction
    suspend fun record(entry: SeekHistoryEntity, keep: Int) {
        insert(entry)
        trim(entry.bookId, keep)
    }

    @Query("SELECT * FROM seek_history WHERE book_id = :bookId ORDER BY created_at DESC, id DESC")
    fun observeForBook(bookId: Long): kotlinx.coroutines.flow.Flow<List<SeekHistoryEntity>>

    @Query("SELECT * FROM seek_history WHERE book_id = :bookId ORDER BY created_at DESC, id DESC")
    suspend fun getForBook(bookId: Long): List<SeekHistoryEntity>
}

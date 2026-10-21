package com.audio.nplayer.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.audio.nplayer.core.database.entity.TranscriptSegmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TranscriptDao {
    @Query("SELECT * FROM transcript_segment WHERE book_id = :bookId ORDER BY start_ms")
    fun observeForBook(bookId: Long): Flow<List<TranscriptSegmentEntity>>

    /** Segments that end after [fromMs], for finding the next untranscribed stretch. */
    @Query("SELECT * FROM transcript_segment WHERE book_id = :bookId AND end_ms > :fromMs ORDER BY start_ms")
    suspend fun getFrom(bookId: Long, fromMs: Long): List<TranscriptSegmentEntity>

    @Insert
    suspend fun insert(segment: TranscriptSegmentEntity): Long

    @Query("DELETE FROM transcript_segment WHERE book_id = :bookId")
    suspend fun deleteForBook(bookId: Long)
}

package com.audio.nplayer.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Listening data. Bookmarks/positions reference files by URI as well as id so they can be
// re-attached if a book is rescanned and its file rows are recreated.

@Entity(
    tableName = "bookmark",
    foreignKeys = [ForeignKey(entity = BookEntity::class, parentColumns = ["id"], childColumns = ["book_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("book_id")],
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "book_id") val bookId: Long,
    @ColumnInfo(name = "file_id") val fileId: Long,
    @ColumnInfo(name = "position_ms") val positionMs: Long,
    @ColumnInfo(name = "global_position_ms") val globalPositionMs: Long,
    val title: String?,
    val note: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "playback_position",
    foreignKeys = [ForeignKey(entity = BookEntity::class, parentColumns = ["id"], childColumns = ["book_id"], onDelete = ForeignKey.CASCADE)],
)
data class PlaybackPositionEntity(
    @PrimaryKey @ColumnInfo(name = "book_id") val bookId: Long,
    @ColumnInfo(name = "file_id") val fileId: Long,
    @ColumnInfo(name = "position_ms") val positionMs: Long,
    @ColumnInfo(name = "global_position_ms") val globalPositionMs: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "listening_session",
    foreignKeys = [ForeignKey(entity = BookEntity::class, parentColumns = ["id"], childColumns = ["book_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("book_id"), Index("started_at")],
)
data class ListeningSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "book_id") val bookId: Long,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long,
    @ColumnInfo(name = "listened_ms") val listenedMs: Long,
    /** Audio cut by "Skip silence" during this session (schema v2). */
    @ColumnInfo(name = "silence_skipped_ms", defaultValue = "0") val silenceSkippedMs: Long = 0,
    /** Book position when the session started and ended (schema v5; null for older sessions). */
    @ColumnInfo(name = "start_position_ms") val startPositionMs: Long? = null,
    @ColumnInfo(name = "end_position_ms") val endPositionMs: Long? = null,
)

/** One row per time a book was finished, so listening again keeps the earlier date (schema v5). */
@Entity(
    tableName = "book_finish",
    foreignKeys = [ForeignKey(entity = BookEntity::class, parentColumns = ["id"], childColumns = ["book_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("book_id")],
)
data class BookFinishEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "book_id") val bookId: Long,
    @ColumnInfo(name = "finished_at") val finishedAt: Long,
)

/** Where the sleep timer last stopped a book, and the places to go back to (schema v5). */
@Entity(
    tableName = "sleep_stop",
    foreignKeys = [ForeignKey(entity = BookEntity::class, parentColumns = ["id"], childColumns = ["book_id"], onDelete = ForeignKey.CASCADE)],
)
data class SleepStopEntity(
    @PrimaryKey @ColumnInfo(name = "book_id") val bookId: Long,
    @ColumnInfo(name = "timer_start_ms") val timerStartMs: Long,
    @ColumnInfo(name = "last_touch_ms") val lastTouchMs: Long,
    @ColumnInfo(name = "stopped_ms") val stoppedMs: Long,
    @ColumnInfo(name = "stopped_at") val stoppedAt: Long,
)

@Entity(tableName = "collection")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "collection_book",
    primaryKeys = ["collection_id", "book_id"],
    foreignKeys = [
        ForeignKey(entity = CollectionEntity::class, parentColumns = ["id"], childColumns = ["collection_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = BookEntity::class, parentColumns = ["id"], childColumns = ["book_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("book_id")],
)
data class CollectionBookEntity(
    @ColumnInfo(name = "collection_id") val collectionId: Long,
    @ColumnInfo(name = "book_id") val bookId: Long,
    val position: Int,
    @ColumnInfo(name = "added_at") val addedAt: Long,
)

@Entity(
    tableName = "seek_history",
    foreignKeys = [ForeignKey(entity = BookEntity::class, parentColumns = ["id"], childColumns = ["book_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["book_id", "created_at"])],
)
data class SeekHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "book_id") val bookId: Long,
    @ColumnInfo(name = "from_global_ms") val fromGlobalMs: Long,
    @ColumnInfo(name = "to_global_ms") val toGlobalMs: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

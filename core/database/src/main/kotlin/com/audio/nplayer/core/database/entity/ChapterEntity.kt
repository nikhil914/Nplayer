package com.audio.nplayer.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chapter",
    foreignKeys = [
        ForeignKey(entity = BookEntity::class, parentColumns = ["id"], childColumns = ["book_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = BookFileEntity::class, parentColumns = ["id"], childColumns = ["file_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["book_id", "global_start_ms"]), Index("file_id")],
)
data class ChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "book_id") val bookId: Long,
    @ColumnInfo(name = "file_id") val fileId: Long,
    val title: String,
    @ColumnInfo(name = "start_ms_in_file") val startMsInFile: Long,
    @ColumnInfo(name = "duration_ms") val durationMs: Long,
    @ColumnInfo(name = "global_start_ms") val globalStartMs: Long,
)

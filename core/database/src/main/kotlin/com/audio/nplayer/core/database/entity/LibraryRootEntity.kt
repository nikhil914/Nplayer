package com.audio.nplayer.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "library_root", indices = [Index(value = ["uri"], unique = true)])
data class LibraryRootEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    /** LibraryRootType name. */
    val type: String,
    @ColumnInfo(name = "added_at") val addedAt: Long,
    @ColumnInfo(name = "access_lost", defaultValue = "0") val accessLost: Boolean = false,
)

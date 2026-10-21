package com.audio.nplayer.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A signed-in home server (v4). Its books live under [rootId] like any library folder:
 * book.root_uri = "<type>://<server id>/<item key>", book_file.relative_path = the server's
 * file id, book_file.uri = the stream URL (no token; headers come from StreamAuth).
 */
@Entity(
    tableName = "remote_server",
    foreignKeys = [ForeignKey(entity = LibraryRootEntity::class, parentColumns = ["id"], childColumns = ["root_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["root_id"], unique = true)],
)
data class RemoteServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "root_id") val rootId: Long,
    /** LibraryRootType name: JELLYFIN or AUDIOBOOKSHELF. */
    val type: String,
    /** e.g. "http://192.168.1.20:8096", no trailing slash. */
    @ColumnInfo(name = "base_url") val baseUrl: String,
    @ColumnInfo(name = "server_name") val serverName: String,
    @ColumnInfo(name = "user_id") val userId: String,
    @ColumnInfo(name = "user_name") val userName: String,
    val token: String,
    @ColumnInfo(name = "refresh_token") val refreshToken: String?,
    @ColumnInfo(name = "device_id") val deviceId: String,
    @ColumnInfo(name = "last_sync_at") val lastSyncAt: Long = 0,
    /** Last sync error shown in Settings, null when the last sync worked. */
    @ColumnInfo(name = "last_error") val lastError: String? = null,
)

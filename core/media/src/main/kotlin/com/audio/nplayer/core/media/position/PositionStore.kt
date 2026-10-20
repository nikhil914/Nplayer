package com.audio.nplayer.core.media.position

import androidx.media3.common.Player
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.PlaybackPositionDao
import com.audio.nplayer.core.database.entity.PlaybackPositionEntity
import com.audio.nplayer.core.media.MediaExtras.bookId
import com.audio.nplayer.core.media.MediaExtras.fileId
import com.audio.nplayer.core.media.MediaExtras.fileStartMs
import com.audio.nplayer.core.media.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists playback positions through a single [SerialPositionWriter] living in the
 * application scope, so the final save on onTaskRemoved/onDestroy still completes.
 */
@Singleton
class PositionStore @Inject constructor(
    private val positionDao: PlaybackPositionDao,
    private val bookDao: BookDao,
    @ApplicationScope private val appScope: CoroutineScope,
) {
    private val writer = SerialPositionWriter(appScope) { s ->
        positionDao.upsert(PlaybackPositionEntity(s.bookId, s.fileId, s.positionMs, s.globalPositionMs, s.updatedAt))
    }

    /** Snapshot the player now (main thread) and queue the write. */
    fun save(player: Player) {
        snapshot(player)?.let(writer::submit)
    }

    suspend fun flush() = writer.flush()

    fun markPlayed(bookId: Long) {
        appScope.launch { runCatching { bookDao.markPlayed(bookId, System.currentTimeMillis()) } }
    }

    companion object {
        fun snapshot(player: Player): PositionSnapshot? {
            val extras = player.currentMediaItem?.mediaMetadata?.extras ?: return null
            val bookId = extras.bookId() ?: return null
            val fileId = extras.fileId() ?: return null
            val pos = player.currentPosition.coerceAtLeast(0)
            return PositionSnapshot(bookId, fileId, pos, extras.fileStartMs() + pos, System.currentTimeMillis())
        }
    }
}

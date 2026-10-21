package com.audio.nplayer.core.remote

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.BookFileDao
import com.audio.nplayer.core.database.dao.RemoteServerDao
import com.audio.nplayer.core.media.NowPlayingSink
import com.audio.nplayer.core.media.PlaybackSnapshot
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.StreamAuth
import dagger.Binds
import dagger.Module
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

/** Background sync of all servers: every 6 hours on a network, and on request. */
@Singleton
class RemoteSync @Inject constructor(@ApplicationContext private val context: Context) {
    private val workManager get() = WorkManager.getInstance(context)
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun schedule() {
        val periodic = PeriodicWorkRequestBuilder<RemoteSyncWorker>(Duration.ofHours(6)).setConstraints(online).build()
        workManager.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, periodic)
    }

    fun syncNow() {
        workManager.enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, OneTimeWorkRequestBuilder<RemoteSyncWorker>().setConstraints(online).build())
    }

    val isSyncing: Flow<Boolean> by lazy {
        workManager.getWorkInfosForUniqueWorkFlow(NOW).map { infos -> infos.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED } }
    }

    private companion object {
        const val PERIODIC = "remote_sync_periodic"
        const val NOW = "remote_sync_now"
    }
}

@HiltWorker
class RemoteSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val library: RemoteLibrary,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        library.syncAll()
        return Result.success()
    }
}

/**
 * Sends the listener's place in a streamed book back to its server (sync between devices):
 * on play/pause and at most every 30 s while playing.
 */
@Singleton
internal class RemoteProgressSink @Inject constructor(
    private val servers: RemoteServerDao,
    private val books: BookDao,
    private val files: BookFileDao,
    private val library: RemoteLibrary,
) : NowPlayingSink {
    private val last = mutableMapOf<Long, Pair<Long, Boolean>>()

    override suspend fun onPlayback(snapshot: PlaybackSnapshot?) {
        snapshot ?: return
        val now = System.currentTimeMillis()
        val previous = last[snapshot.bookId]
        if (previous != null && previous.second == snapshot.isPlaying && now - previous.first < PUSH_EVERY_MS) return
        val book = books.getById(snapshot.bookId) ?: return
        val server = servers.getAll().firstOrNull { it.rootId == book.libraryRootId } ?: return
        last[snapshot.bookId] = now to snapshot.isPlaying
        val key = book.rootUri.substringAfter("://${server.id}/")
        val remoteFiles = files.getForBook(book.id).map { RemoteFile(it.relativePath, it.displayName, it.uri, it.durationMs, it.mimeType) }
        val finished = book.status == BookStatus.FINISHED.name
        runCatching {
            library.client(server).reportProgress(ProgressUpdate(key, remoteFiles, snapshot.globalPositionMs, finished, paused = !snapshot.isPlaying))
        }
    }

    private companion object {
        const val PUSH_EVERY_MS = 30_000L
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RemoteModule {
    @Binds abstract fun streamAuth(impl: RemoteStreamAuth): StreamAuth

    @Binds @IntoSet abstract fun progressSink(impl: RemoteProgressSink): NowPlayingSink
}

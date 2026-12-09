package com.audio.nplayer.core.scanner.work

import android.content.Context
import android.provider.MediaStore
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.audio.nplayer.core.scanner.LibraryScanner
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Folder watch (Settings → Library → "Find new books automatically"):
 * an incremental rescan once a day while the battery isn't low, plus one shortly after
 * MediaStore reports new or changed audio. Off → both are cancelled.
 */
@Singleton
class LibraryWatch @Inject constructor(@ApplicationContext private val context: Context) {

    private val workManager get() = WorkManager.getInstance(context)

    fun apply(enabled: Boolean) {
        if (enabled) {
            val daily = PeriodicWorkRequestBuilder<LibraryWatchWorker>(Duration.ofDays(1))
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()
            workManager.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, daily)
            watchMediaStore(workManager, ExistingWorkPolicy.KEEP)
        } else {
            workManager.cancelUniqueWork(DAILY)
            workManager.cancelUniqueWork(MEDIA_STORE)
        }
    }

    internal companion object {
        const val DAILY = "library_watch_daily"
        const val MEDIA_STORE = "library_watch_media_store"

        /** Content-URI triggers fire once, so the worker re-arms itself after each run. */
        fun watchMediaStore(workManager: WorkManager, policy: ExistingWorkPolicy) {
            val constraints = Constraints.Builder()
                .addContentUriTrigger(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true)
                .setTriggerContentUpdateDelay(Duration.ofMinutes(1))
                .setTriggerContentMaxDelay(Duration.ofMinutes(10))
                .build()
            val request = OneTimeWorkRequestBuilder<LibraryWatchWorker>()
                .setConstraints(constraints)
                .addTag(MEDIA_STORE)
                .build()
            workManager.enqueueUniqueWork(MEDIA_STORE, policy, request)
        }
    }
}

/** Asks for an incremental scan (joins a running one); re-arms the MediaStore watch. */
@HiltWorker
class LibraryWatchWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val scanner: LibraryScanner,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        scanner.requestScan(full = false, userStarted = false)
        if (LibraryWatch.MEDIA_STORE in tags) LibraryWatch.watchMediaStore(WorkManager.getInstance(applicationContext), ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}

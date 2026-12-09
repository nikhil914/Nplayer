package com.audio.nplayer.core.scanner.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.audio.nplayer.core.scanner.LibraryScanEngine
import com.audio.nplayer.core.scanner.ScanProgress
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@HiltWorker
class LibraryScanWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val engine: LibraryScanEngine,
    private val notifications: ScanNotifications,
) : CoroutineWorker(context, params) {

    @Volatile private var latest = ScanProgress(0, 0)
    @Volatile private var inForeground = false
    private var lastNotifyAt = 0L

    override suspend fun doWork(): Result = coroutineScope {
        val full = inputData.getBoolean(KEY_FULL, false)
        val userStarted = inputData.getBoolean(KEY_USER_STARTED, false)
        // Only show a notification if the scan is still running after a few seconds, and only for
        // scans the user started (dataSync foreground services must be user-initiated).
        val promote = launch {
            if (!userStarted) return@launch
            delay(FOREGROUND_AFTER_MS)
            inForeground = tryForeground(latest)
        }
        try {
            engine.scan(full) { progress ->
                latest = progress
                setProgress(workDataOf(KEY_BOOKS to progress.booksFound, KEY_FILES to progress.filesProcessed))
                maybeUpdateNotification(progress)
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(workDataOf(KEY_ERROR to (e.message ?: e.javaClass.simpleName)))
        } finally {
            promote.cancel()
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = notifications.foregroundInfo(latest)

    private suspend fun maybeUpdateNotification(progress: ScanProgress) {
        if (!inForeground) return
        val now = System.currentTimeMillis()
        if (now - lastNotifyAt < NOTIFY_INTERVAL_MS) return
        lastNotifyAt = now
        tryForeground(progress)
    }

    /** Android 12+ refuses foreground promotion from the background; the scan simply continues. */
    private suspend fun tryForeground(progress: ScanProgress): Boolean = try {
        setForeground(notifications.foregroundInfo(progress))
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    companion object {
        const val UNIQUE_NAME = "library_scan"
        const val KEY_FULL = "full"
        const val KEY_USER_STARTED = "user_started"
        const val KEY_BOOKS = "books"
        const val KEY_FILES = "files"
        const val KEY_ERROR = "error"
        private const val FOREGROUND_AFTER_MS = 5_000L
        private const val NOTIFY_INTERVAL_MS = 1_000L
    }
}

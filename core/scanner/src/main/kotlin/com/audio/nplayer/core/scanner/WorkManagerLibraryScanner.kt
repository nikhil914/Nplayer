package com.audio.nplayer.core.scanner

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.audio.nplayer.core.scanner.work.LibraryScanWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class WorkManagerLibraryScanner @Inject constructor(
    @ApplicationContext private val context: Context,
) : LibraryScanner {

    private val workManager get() = WorkManager.getInstance(context)

    // Lazy: WorkManager is initialised on first use (Configuration.Provider), not at injection time.
    override val state: Flow<ScanState> by lazy {
        workManager.getWorkInfosForUniqueWorkFlow(LibraryScanWorker.UNIQUE_NAME)
            .map { infos -> infos.lastOrNull()?.toScanState() ?: ScanState.Idle }
            .distinctUntilChanged()
    }

    override fun requestScan(full: Boolean, userStarted: Boolean) {
        val request = OneTimeWorkRequestBuilder<LibraryScanWorker>()
            .setInputData(workDataOf(LibraryScanWorker.KEY_FULL to full, LibraryScanWorker.KEY_USER_STARTED to userStarted))
            .addTag(LibraryScanWorker.UNIQUE_NAME)
            .build()
        // A full rescan (or a new root) restarts any running scan; routine rescans join it.
        val policy = if (full) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        workManager.enqueueUniqueWork(LibraryScanWorker.UNIQUE_NAME, policy, request)
    }

    private fun WorkInfo.toScanState(): ScanState = when (state) {
        WorkInfo.State.RUNNING, WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> ScanState.Running(
            booksFound = progress.getInt(LibraryScanWorker.KEY_BOOKS, 0),
            filesProcessed = progress.getInt(LibraryScanWorker.KEY_FILES, 0),
        )
        WorkInfo.State.FAILED -> ScanState.Failed(outputData.getString(LibraryScanWorker.KEY_ERROR).orEmpty())
        WorkInfo.State.SUCCEEDED, WorkInfo.State.CANCELLED -> ScanState.Idle
    }
}

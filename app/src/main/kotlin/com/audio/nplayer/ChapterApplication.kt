package com.audio.nplayer

import android.app.Application
import android.os.StrictMode
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.scanner.LibraryScanner
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.audio.nplayer.core.remote.RemoteSync
import com.audio.nplayer.core.scanner.work.LibraryWatch
import com.audio.nplayer.feature.settings.backup.BackupScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ChapterApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var libraryScanner: LibraryScanner
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var libraryWatch: LibraryWatch
    @Inject lateinit var backupScheduler: BackupScheduler
    @Inject lateinit var remoteSync: RemoteSync

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        if (BuildConfig.DEBUG) enableStrictMode()
        super.onCreate()
        // Settings → "Rescan when the app opens" (default on). Incremental and off the main
        // thread; with no roots it finishes immediately.
        appScope.launch { if (settings.rescanOnStart.first()) libraryScanner.requestScan(full = false, userStarted = false) }
        // Home servers: refresh their books and progress now and every 6 hours (no-op without servers).
        remoteSync.schedule()
        remoteSync.syncNow()
        // Background jobs follow their settings (folder watch, scheduled backup).
        appScope.launch {
            settings.automationSettings.map { it.watchFolders }.distinctUntilChanged().collect(libraryWatch::apply)
        }
        appScope.launch {
            settings.automationSettings.map { it.backupSchedule to it.backupFolderUri }.distinctUntilChanged()
                .collect { (schedule, folder) -> backupScheduler.apply(schedule, folder) }
        }
    }

    /** Debug builds must stay StrictMode-clean: no disk or network IO on the main thread. */
    private fun enableStrictMode() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .detectCustomSlowCalls()
                .penaltyLog()
                .build(),
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectLeakedClosableObjects()
                .detectLeakedSqlLiteObjects()
                .detectActivityLeaks()
                .detectContentUriWithoutPermission()
                .penaltyLog()
                .build(),
        )
    }
}

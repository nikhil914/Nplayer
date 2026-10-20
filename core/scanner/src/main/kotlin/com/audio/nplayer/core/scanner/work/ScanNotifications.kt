package com.audio.nplayer.core.scanner.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import com.audio.nplayer.core.scanner.R
import com.audio.nplayer.core.scanner.ScanProgress
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Progress notification for scans that run longer than a few seconds. */
class ScanNotifications @Inject constructor(@ApplicationContext private val context: Context) {

    fun foregroundInfo(progress: ScanProgress): ForegroundInfo {
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_scan)
            .setContentTitle(context.getString(R.string.scanner_notification_title))
            .setContentText(
                context.resources.getQuantityString(R.plurals.scanner_notification_progress, progress.booksFound, progress.booksFound, progress.filesProcessed),
            )
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureChannel() {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.scanner_channel_name), NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            },
        )
    }

    private companion object {
        const val CHANNEL_ID = "library_scan"
        const val NOTIFICATION_ID = 1001
    }
}

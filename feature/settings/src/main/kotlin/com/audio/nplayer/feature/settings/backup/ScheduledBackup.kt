package com.audio.nplayer.feature.settings.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.model.AutomationSettings
import com.audio.nplayer.core.model.BackupSchedule
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scheduled automatic backup into a folder the user picked (any SAF provider, including a
 * Drive folder through the system picker), so the app itself never goes online.
 */
@Singleton
class BackupScheduler @Inject constructor(@ApplicationContext private val context: Context) {
    fun apply(schedule: BackupSchedule, folderUri: String?) {
        val workManager = WorkManager.getInstance(context)
        if (schedule == BackupSchedule.OFF || folderUri == null) {
            workManager.cancelUniqueWork(UNIQUE_NAME)
            return
        }
        val every = if (schedule == BackupSchedule.DAILY) Duration.ofDays(1) else Duration.ofDays(7)
        val request = PeriodicWorkRequestBuilder<ScheduledBackupWorker>(every)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        workManager.enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    private companion object {
        const val UNIQUE_NAME = "scheduled_backup"
    }
}

/** File names, newest kept: `chapter-backup-2026-10-21.json` (a second one that day gets "-2"). */
internal object BackupFiles {
    const val PREFIX = "chapter-backup-"
    const val SUFFIX = ".json"

    fun nameFor(date: LocalDate, existing: Collection<String>): String {
        val base = PREFIX + date
        if (base + SUFFIX !in existing) return base + SUFFIX
        return (2..Int.MAX_VALUE).asSequence().map { "$base-$it$SUFFIX" }.first { it !in existing }
    }

    /** Which of our backup files to delete so that only the newest [keep] remain. */
    fun toDelete(names: List<String>, keep: Int): List<String> =
        names.filter { it.startsWith(PREFIX) && it.endsWith(SUFFIX) }.sortedWith(compareByDescending<String> { it.dateKey() }.thenByDescending { it.copyNumber() }).drop(keep)

    private fun String.dateKey(): String = removePrefix(PREFIX).take(DATE_LENGTH)
    private fun String.copyNumber(): Int = removePrefix(PREFIX).removeSuffix(SUFFIX).drop(DATE_LENGTH).removePrefix("-").toIntOrNull() ?: 1

    private const val DATE_LENGTH = 10
}

@HiltWorker
internal class ScheduledBackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val backups: SafBackupRepository,
    private val settings: SettingsRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val folder = settings.automationSettings.first().backupFolderUri ?: return Result.success()
        return try {
            withContext(Dispatchers.IO) { writeInto(folder.toUri()) }
            settings.updateAutomation { it.copy(lastBackupAt = System.currentTimeMillis()) }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            Result.failure() // folder access was revoked; Settings shows the last successful date
        } catch (e: Exception) {
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    private suspend fun writeInto(tree: Uri) {
        val resolver = applicationContext.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val children = listChildren(tree)
        val name = BackupFiles.nameFor(LocalDate.now(), children.keys)
        val doc = DocumentsContract.createDocument(resolver, parent, MIME, name) ?: error("Cannot create $name")
        resolver.openOutputStream(doc, "wt")?.use { it.write(BackupCodec.encode(backups.snapshot()).toByteArray()) } ?: error("Cannot write $name")
        val all = children.keys + name
        BackupFiles.toDelete(all.toList(), AutomationSettings.BACKUPS_KEPT).forEach { old ->
            children[old]?.let { runCatching { DocumentsContract.deleteDocument(resolver, it) } }
        }
    }

    /** Display name → document URI of the folder's direct children. */
    private fun listChildren(tree: Uri): Map<String, Uri> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val out = mutableMapOf<String, Uri>()
        applicationContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1) ?: continue
                out[name] = DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0))
            }
        }
        return out
    }

    private companion object {
        const val MIME = "application/json"
        const val MAX_ATTEMPTS = 3
    }
}

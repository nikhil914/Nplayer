package com.audio.nplayer.core.scanner.audio

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.room.withTransaction
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.database.dao.BookFileDao
import com.audio.nplayer.core.database.dao.ChapterDao
import com.audio.nplayer.core.database.entity.ChapterEntity
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SuggestState {
    data object Idle : SuggestState
    data class Running(val progress: Float) : SuggestState
    /** Suggested chapter starts on the book's global timeline (always includes 0). */
    data class Ready(val startsMs: List<Long>) : SuggestState
    data object Failed : SuggestState
}

/**
 * "Suggest chapters" for books whose files have no chapter marks: the audio is decoded on the
 * phone, long pauses are found, and the user reviews the result before it replaces the chapters.
 */
@Singleton
class ChapterSuggestions @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: ChapterDatabase,
    private val fileDao: BookFileDao,
    private val chapterDao: ChapterDao,
) {
    private val workManager get() = WorkManager.getInstance(context)

    fun start(bookId: Long) {
        val request = OneTimeWorkRequestBuilder<ChapterSuggestWorker>()
            .setInputData(workDataOf(ChapterSuggestWorker.KEY_BOOK to bookId))
            .build()
        workManager.enqueueUniqueWork(name(bookId), ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(bookId: Long) {
        workManager.cancelUniqueWork(name(bookId))
        workManager.pruneWork()
    }

    fun state(bookId: Long): Flow<SuggestState> = workManager.getWorkInfosForUniqueWorkFlow(name(bookId)).map { infos ->
        val info = infos.lastOrNull() ?: return@map SuggestState.Idle
        when (info.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> SuggestState.Running(0f)
            WorkInfo.State.RUNNING -> SuggestState.Running(info.progress.getFloat(ChapterSuggestWorker.KEY_PROGRESS, 0f))
            WorkInfo.State.SUCCEEDED -> SuggestState.Ready(info.outputData.getLongArray(ChapterSuggestWorker.KEY_STARTS)?.toList().orEmpty())
            WorkInfo.State.FAILED -> SuggestState.Failed
            WorkInfo.State.CANCELLED -> SuggestState.Idle
        }
    }

    /** Replaces the book's chapters with [startsMs], titled "Chapter N" via [title]. */
    suspend fun apply(bookId: Long, startsMs: List<Long>, title: (Int) -> String) {
        val files = fileDao.getForBook(bookId)
        val fileStarts = files.runningFold(0L) { acc, f -> acc + f.durationMs }
        val total = fileStarts.last()
        val starts = (startsMs + fileStarts.dropLast(1)).filter { it in 0 until total }.distinct().sorted()
        val rows = starts.mapIndexed { i, start ->
            val fileIndex = fileStarts.indexOfLast { it <= start }.coerceIn(0, files.lastIndex)
            val end = starts.getOrNull(i + 1) ?: total
            ChapterEntity(
                bookId = bookId, fileId = files[fileIndex].id, title = title(i + 1),
                startMsInFile = start - fileStarts[fileIndex], durationMs = end - start, globalStartMs = start,
            )
        }
        db.withTransaction {
            chapterDao.deleteForBook(bookId)
            chapterDao.insertAll(rows)
        }
        workManager.pruneWork()
    }

    private fun name(bookId: Long) = "suggest_chapters_$bookId"
}

/** Decodes a book's files and returns suggested chapter starts (see [ChapterSuggester]). */
class ChapterAnalysis @Inject constructor(
    private val decoder: PcmDecoder,
    private val fileDao: BookFileDao,
) {
    suspend fun suggest(bookId: Long, onProgress: suspend (Float) -> Unit = {}): List<Long> {
        val files = fileDao.getForBook(bookId).takeIf { it.isNotEmpty() } ?: error("Book $bookId has no files")
        val total = files.sumOf { it.durationMs }.coerceAtLeast(1)
        val silences = mutableListOf<Silence>()
        var offset = 0L
        files.forEach { file ->
            silences += silencesIn(file.uri, offset) { inFileMs -> onProgress(((offset + inFileMs).toFloat() / total).coerceIn(0f, 1f)) }
            offset += file.durationMs
        }
        val fileStarts = files.runningFold(0L) { acc, f -> acc + f.durationMs }.dropLast(1)
        return ChapterSuggester.suggest(silences, total, fileStarts)
    }

    /** Decodes one file into 100 ms loudness windows, then finds its silences. */
    private suspend fun silencesIn(uri: String, offsetMs: Long, progress: suspend (Long) -> Unit): List<Silence> {
        val windows = ArrayList<Float>()
        var pending = ShortArray(0)
        var pendingCount = 0
        var lastReport = -PROGRESS_EVERY_MS
        decoder.decode(uri) { samples, count, rate, timeMs ->
            val perWindow = (rate * WINDOW_MS / 1_000).toInt().coerceAtLeast(1)
            if (pending.size < perWindow) pending = ShortArray(perWindow)
            var i = 0
            while (i < count) {
                val take = minOf(perWindow - pendingCount, count - i)
                System.arraycopy(samples, i, pending, pendingCount, take)
                pendingCount += take
                i += take
                if (pendingCount == perWindow) {
                    windows += PcmMath.rmsDb(pending, 0, perWindow)
                    pendingCount = 0
                }
            }
            if (timeMs - lastReport >= PROGRESS_EVERY_MS) {
                lastReport = timeMs
                progress(timeMs)
            }
            true
        }
        val db = windows.toFloatArray()
        return SilenceDetector.find(db, WINDOW_MS, offsetMs, SilenceDetector.threshold(db), MIN_SILENCE_MS)
    }

    private companion object {
        const val WINDOW_MS = 100L
        const val MIN_SILENCE_MS = 1_500L
        const val PROGRESS_EVERY_MS = 30_000L
    }
}

@HiltWorker
class ChapterSuggestWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val analysis: ChapterAnalysis,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        val starts = analysis.suggest(inputData.getLong(KEY_BOOK, -1)) { setProgress(workDataOf(KEY_PROGRESS to it)) }
        Result.success(workDataOf(KEY_STARTS to starts.toLongArray()))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure()
    }

    companion object {
        const val KEY_BOOK = "book_id"
        const val KEY_PROGRESS = "progress"
        const val KEY_STARTS = "starts"
    }
}

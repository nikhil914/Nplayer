package com.audio.nplayer.playback

import android.content.Context
import android.net.Uri
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.database.entity.BookEntity
import com.audio.nplayer.core.database.entity.BookFileEntity
import com.audio.nplayer.core.database.entity.ChapterEntity
import com.audio.nplayer.core.database.entity.LibraryRootEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.sin

/** Writes a mono 16-bit PCM WAV sine tone; ExoPlayer plays it from file:// without any decoder setup. */
fun writeWav(file: File, seconds: Int, freqHz: Double = 440.0, sampleRate: Int = 16_000): File {
    val samples = seconds * sampleRate
    DataOutputStream(FileOutputStream(file).buffered()).use { out ->
        fun le32(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte()))
        fun le16(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte()))
        out.writeBytes("RIFF"); le32(36 + samples * 2); out.writeBytes("WAVE")
        out.writeBytes("fmt "); le32(16); le16(1); le16(1); le32(sampleRate); le32(sampleRate * 2); le16(2); le16(16)
        out.writeBytes("data"); le32(samples * 2)
        for (i in 0 until samples) le16((sin(2 * PI * freqHz * i / sampleRate) * 8_000).toInt())
    }
    return file
}

/** Inserts a 2-file book (each file one chapter) and returns its id. */
/** [firstFileHz] = 0.0 makes the first file pure silence (skip-silence tests). */
suspend fun insertTwoFileBook(context: Context, db: ChapterDatabase, secondsPerFile: Int = 20, firstFileHz: Double = 440.0): Long {
    val dir = File(context.filesDir, "fixture-book").apply { mkdirs() }
    val f1 = writeWav(File(dir, "01.wav"), secondsPerFile, firstFileHz)
    val f2 = writeWav(File(dir, "02.wav"), secondsPerFile, 660.0)
    val rootId = db.libraryRootDao().insert(LibraryRootEntity(uri = "test://root", displayName = "Test", type = "SAF_TREE", addedAt = 0))
    val ms = secondsPerFile * 1000L
    val bookId = db.bookDao().insert(
        BookEntity(
            libraryRootId = rootId, title = "Fixture Book", author = "Test Author", narrator = null, series = null,
            seriesIndex = null, genre = null, year = null, description = null, rootUri = Uri.fromFile(dir).toString(),
            coverUri = null, totalDurationMs = 2 * ms, addedAt = 0, lastPlayedAt = null, status = "NOT_STARTED", playbackSpeed = null,
        ),
    )
    val ids = db.bookFileDao().insertAll(
        listOf(f1, f2).mapIndexed { i, f ->
            BookFileEntity(
                bookId = bookId, uri = Uri.fromFile(f).toString(), displayName = f.name, relativePath = f.name,
                index = i, durationMs = ms, size = f.length(), lastModified = f.lastModified(), mimeType = "audio/wav",
            )
        },
    )
    db.chapterDao().insertAll(ids.mapIndexed { i, id -> ChapterEntity(bookId = bookId, fileId = id, title = "Part ${i + 1}", startMsInFile = 0, durationMs = ms, globalStartMs = i * ms) })
    return bookId
}

suspend fun waitUntil(timeoutMs: Long = 10_000, message: String = "condition", condition: suspend () -> Boolean) {
    try {
        withTimeout(timeoutMs) { while (!condition()) delay(50) }
    } catch (e: Exception) {
        throw AssertionError("Timed out waiting for $message", e)
    }
}

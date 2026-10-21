package com.audio.nplayer.playback

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.database.entity.BookEntity
import com.audio.nplayer.core.database.entity.BookFileEntity
import com.audio.nplayer.core.database.entity.LibraryRootEntity
import com.audio.nplayer.core.scanner.audio.ChapterAnalysis
import com.audio.nplayer.core.scanner.audio.ChapterSuggestions
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Decodes a real (generated) file on the device and turns its long pause into a chapter. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class ChapterSuggestionsTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var db: ChapterDatabase
    @Inject lateinit var analysis: ChapterAnalysis
    @Inject lateinit var suggestions: ChapterSuggestions

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before fun setUp() {
        hilt.inject()
        TestDatabaseModule.reset(db)
    }

    @Test
    fun longPauseBecomesAChapter(): Unit = runBlocking {
        // 4 min of "speech" (a tone with 0.5 s gaps), a 4 s pause, then 4 more minutes.
        val file = writeSpeechLikeWav(File(context.filesDir, "one-file-book.wav"), minutesBefore = 4, pauseMs = 4_000, minutesAfter = 4)
        val bookId = withContext(Dispatchers.IO) { insertOneFileBook(file, durationMs = 8 * 60_000L + 4_000) }

        val starts = analysis.suggest(bookId)
        assertEquals("starts $starts", 2, starts.size)
        assertEquals(0L, starts[0])
        assertTrue("second start ${starts[1]}", abs(starts[1] - (4 * 60_000L + 4_000)) < 1_000)

        suggestions.apply(bookId, starts) { "Chapter $it" }
        val chapters = withContext(Dispatchers.IO) { db.chapterDao().getForBook(bookId) }
        assertEquals(listOf("Chapter 1", "Chapter 2"), chapters.map { it.title })
        assertEquals(starts[1], chapters[1].globalStartMs)
        assertEquals(chapters[1].globalStartMs, chapters[1].startMsInFile)
    }

    private suspend fun insertOneFileBook(file: File, durationMs: Long): Long {
        val rootId = db.libraryRootDao().insert(LibraryRootEntity(uri = "test://root", displayName = "Test", type = "SAF_TREE", addedAt = 0))
        val bookId = db.bookDao().insert(
            BookEntity(
                libraryRootId = rootId, title = "One File", author = null, narrator = null, series = null, seriesIndex = null,
                genre = null, year = null, description = null, rootUri = Uri.fromFile(file).toString(), coverUri = null,
                totalDurationMs = durationMs, addedAt = 0, lastPlayedAt = null, status = "NOT_STARTED", playbackSpeed = null,
            ),
        )
        db.bookFileDao().insertAll(
            listOf(
                BookFileEntity(
                    bookId = bookId, uri = Uri.fromFile(file).toString(), displayName = file.name, relativePath = file.name,
                    index = 0, durationMs = durationMs, size = file.length(), lastModified = file.lastModified(), mimeType = "audio/wav",
                ),
            ),
        )
        return bookId
    }

    /** 8 kHz mono WAV: tone bursts of 2.5 s with 0.5 s gaps (like sentences), one long pause in the middle. */
    private fun writeSpeechLikeWav(file: File, minutesBefore: Int, pauseMs: Int, minutesAfter: Int): File {
        val rate = 8_000
        val before = minutesBefore * 60 * rate
        val pause = pauseMs * rate / 1_000
        val total = before + pause + minutesAfter * 60 * rate
        DataOutputStream(FileOutputStream(file).buffered()).use { out ->
            fun le32(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte()))
            fun le16(v: Int) = out.write(byteArrayOf(v.toByte(), (v shr 8).toByte()))
            out.writeBytes("RIFF"); le32(36 + total * 2); out.writeBytes("WAVE")
            out.writeBytes("fmt "); le32(16); le16(1); le16(1); le32(rate); le32(rate * 2); le16(2); le16(16)
            out.writeBytes("data"); le32(total * 2)
            for (i in 0 until total) {
                val inPause = i in before until before + pause
                val inGap = (i % (3 * rate)) >= (2.5 * rate).toInt()
                val v = if (inPause || inGap) 0 else (sin(2 * PI * 300.0 * i / rate) * 6_000).toInt()
                le16(v)
            }
        }
        return file
    }
}

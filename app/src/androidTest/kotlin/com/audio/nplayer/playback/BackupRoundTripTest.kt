package com.audio.nplayer.playback

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.database.entity.BookmarkEntity
import com.audio.nplayer.core.database.entity.CollectionEntity
import com.audio.nplayer.core.database.entity.PlaybackPositionEntity
import com.audio.nplayer.feature.settings.backup.BackupRepository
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
import java.io.File
import javax.inject.Inject

/** Export → wipe user data → import restores progress, status, bookmarks and collections. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class BackupRoundTripTest {

    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var db: ChapterDatabase
    @Inject lateinit var backups: BackupRepository

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var bookId = 0L

    @Before fun setUp() = runBlocking {
        hilt.inject()
        withContext(Dispatchers.IO) { TestDatabaseModule.reset(db) }
        bookId = insertTwoFileBook(context, db)
    }

    @Test
    fun roundTrip() = runBlocking {
        val files = db.bookFileDao().getForBook(bookId).sortedBy { it.index }
        db.playbackPositionDao().upsert(PlaybackPositionEntity(bookId, files[1].id, 6_000, 26_000, 1))
        db.bookDao().restoreUserState(bookId, "IN_PROGRESS", favorite = true, hidden = false, speed = 1.5f, lastPlayedAt = 42)
        db.bookmarkDao().insert(BookmarkEntity(bookId = bookId, fileId = files[0].id, positionMs = 5_000, globalPositionMs = 5_000, title = "Mark", note = "n", createdAt = 7))
        val collection = db.collectionDao().insert(CollectionEntity(name = "Favourites", createdAt = 1))
        db.collectionDao().addBooks(collection, listOf(bookId), 1)

        val file = File(context.cacheDir, "backup-test.json").apply { delete() }
        backups.export(Uri.fromFile(file).toString())
        assertTrue(file.readText().contains("\"format\": \"chapter-backup\""))

        // Wipe the user data, keep the scanned book.
        db.playbackPositionDao().delete(bookId)
        db.bookDao().restoreUserState(bookId, "NOT_STARTED", favorite = false, hidden = false, speed = null, lastPlayedAt = null)
        db.bookmarkDao().getAll().forEach { db.bookmarkDao().delete(it.id) }
        db.collectionDao().delete(collection)

        val result = backups.import(Uri.fromFile(file).toString())
        assertEquals(1, result.booksMatched)
        assertEquals(0, result.booksMissing)

        val position = db.playbackPositionDao().get(bookId)!!
        assertEquals(26_000L, position.globalPositionMs)
        assertEquals(files[1].id, position.fileId)
        assertEquals(6_000L, position.positionMs)
        val book = db.bookDao().getById(bookId)!!
        assertEquals("IN_PROGRESS", book.status)
        assertTrue(book.isFavorite)
        assertEquals(1.5f, book.playbackSpeed)
        assertEquals(listOf("Mark"), db.bookmarkDao().getAll().map { it.title })
        val restored = db.collectionDao().getAll().single()
        assertEquals("Favourites", restored.name)
        assertEquals(listOf(bookId), db.collectionDao().getBookIds(restored.id))

        // Importing again doesn't duplicate bookmarks or collections.
        backups.import(Uri.fromFile(file).toString())
        assertEquals(1, db.bookmarkDao().getAll().size)
        assertEquals(1, db.collectionDao().getAll().size)
    }
}

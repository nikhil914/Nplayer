package com.audio.nplayer.feature.settings

import com.audio.nplayer.feature.settings.backup.Backup
import com.audio.nplayer.feature.settings.backup.BackupCodec
import com.audio.nplayer.feature.settings.backup.BackupFormatException
import com.audio.nplayer.feature.settings.backup.BackupRules
import com.audio.nplayer.feature.settings.backup.BookBackup
import com.audio.nplayer.feature.settings.backup.BookmarkBackup
import com.audio.nplayer.feature.settings.backup.CollectionBackup
import com.audio.nplayer.feature.settings.backup.SettingsBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupTest {

    private val backup = Backup(
        exportedAt = 123,
        books = listOf(
            BookBackup(
                rootUri = "content://tree/a", title = "Dune", author = "Frank Herbert", status = "IN_PROGRESS",
                positionMs = 61_000, lastPlayedAt = 99, speed = 1.25f, favorite = true,
                bookmarks = listOf(BookmarkBackup(30_000, "Arrakis", "note", 5)),
                finishedAt = listOf(7, 8), rating = 4, reviewNote = "Again in a year",
            ),
        ),
        collections = listOf(CollectionBackup("Sci-fi", listOf("content://tree/a"))),
        settings = SettingsBackup(defaultSpeed = 1.1f, libraryTabs = listOf("BOOKS", "SERIES"), weeklyGoalMinutes = 300),
    )

    @Test
    fun `round trip keeps everything`() {
        assertEquals(backup, BackupCodec.decode(BackupCodec.encode(backup)))
    }

    @Test
    fun `unknown fields from newer minor exports are ignored`() {
        val text = BackupCodec.encode(backup).replaceFirst("{", "{\n  \"futureField\": 1,")
        assertEquals(backup, BackupCodec.decode(text))
    }

    @Test
    fun `backups from before finish dates still import`() {
        val old = BackupCodec.decode("""{"format":"chapter-backup","version":1,"exportedAt":1,"books":[{"rootUri":"a","title":"Dune","status":"FINISHED"}],"settings":{}}""")
        assertEquals(emptyList<Long>(), old.books.single().finishedAt)
        assertNull(old.books.single().rating)
        assertNull(old.settings?.weeklyGoalMinutes)
    }

    @Test(expected = BackupFormatException::class)
    fun `other json is rejected`() {
        BackupCodec.decode("""{"format":"something-else","version":1,"exportedAt":1}""")
    }

    @Test(expected = BackupFormatException::class)
    fun `newer format version is rejected`() {
        BackupCodec.decode(BackupCodec.encode(backup.copy(version = Backup.VERSION + 1)))
    }

    @Test(expected = BackupFormatException::class)
    fun `garbage is rejected`() {
        BackupCodec.decode("not json")
    }

    @Test
    fun `books match by uri first, then title and author ignoring case`() {
        val library = listOf(
            BackupRules.LibraryBook(1, "content://tree/b", "DUNE", "frank herbert"),
            BackupRules.LibraryBook(2, "content://tree/a", "Dune (unabridged)", "Frank Herbert"),
        )
        val book = backup.books.single()
        assertEquals(2L, BackupRules.match(book, library)?.id)
        assertEquals(1L, BackupRules.match(book, library.take(1))?.id)
        assertNull(BackupRules.match(book.copy(rootUri = "x", title = "Emma"), library))
    }

    @Test
    fun `global position maps onto the right file`() {
        val files = listOf(BackupRules.FileSpan(10, 20_000), BackupRules.FileSpan(11, 20_000))
        assertEquals(10L to 5_000L, BackupRules.locate(5_000, files))
        assertEquals(11L to 0L, BackupRules.locate(20_000, files))
        assertEquals(11L to 20_000L, BackupRules.locate(99_000, files)) // clamped to the end
        assertNull(BackupRules.locate(1, emptyList()))
    }
}

package com.audio.nplayer.core.media

import com.audio.nplayer.core.media.browse.BrowseNode
import com.audio.nplayer.core.media.browse.BrowseRules
import com.audio.nplayer.core.media.logic.ExternalStartPolicy
import com.audio.nplayer.core.media.logic.ExternalStartPolicy.Caller
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowseRulesTest {

    private fun book(id: Long, title: String, author: String? = null, narrator: String? = null, series: String? = null, status: BookStatus = BookStatus.NOT_STARTED, played: Long? = null) =
        Book(id, title, author, narrator, series, null, null, null, null, "c://$id", null, 1_000, 0, played, status, null, false, false)

    private val books = listOf(
        book(1, "The Hobbit", "J. R. R. Tolkien", "Andy Serkis", status = BookStatus.IN_PROGRESS, played = 50),
        book(2, "Dune", "Frank Herbert", status = BookStatus.IN_PROGRESS, played = 90),
        book(3, "Éclair Stories", "frank herbert", status = BookStatus.FINISHED, played = 99),
        book(4, "Leviathan Wakes", "James S. A. Corey", series = "The Expanse"),
    )

    @Test
    fun `root has four tabs and ids round-trip`() {
        assertEquals(4, BrowseNode.tabs.size)
        (BrowseNode.tabs + BrowseNode.Root + BrowseNode.Author("A: B") + BrowseNode.Collection(7)).forEach {
            assertEquals(it, BrowseNode.parse(it.id))
        }
        assertNull(BrowseNode.parse("collection:x"))
        assertNull(BrowseNode.parse("book:1"))
    }

    @Test
    fun `continue listening is in-progress books, most recent first`() {
        assertEquals(listOf(2L, 1L), BrowseRules.continueListening(books).map { it.id })
    }

    @Test
    fun `authors are merged case-insensitively and sorted`() {
        assertEquals(listOf("Frank Herbert" to 2, "J. R. R. Tolkien" to 1, "James S. A. Corey" to 1), BrowseRules.authors(books))
        assertEquals(listOf(2L, 3L), BrowseRules.byAuthor(books, "FRANK HERBERT").map { it.id })
    }

    @Test
    fun `books are sorted by title ignoring accents`() {
        assertEquals(listOf(2L, 3L, 4L, 1L), BrowseRules.byTitle(books).map { it.id })
    }

    @Test
    fun `search ranks title over author over narrator over series`() {
        assertEquals(listOf(1L), BrowseRules.search(books, "hobbit").map { it.id })
        assertEquals(listOf(1L), BrowseRules.search(books, "serkis").map { it.id })
        assertEquals(listOf(4L), BrowseRules.search(books, "expanse").map { it.id })
        // Two author matches: most recently played first.
        assertEquals(listOf(3L, 2L), BrowseRules.search(books, "herbert").map { it.id })
        assertEquals(emptyList<Book>(), BrowseRules.search(books, "  "))
    }

    @Test
    fun `paging is safe at the edges`() {
        val items = (1..5).toList()
        assertEquals(listOf(3, 4), BrowseRules.page(items, 1, 2))
        assertEquals(listOf(5), BrowseRules.page(items, 2, 2))
        assertEquals(emptyList<Int>(), BrowseRules.page(items, 9, 2))
        assertEquals(items, BrowseRules.page(items, 0, Int.MAX_VALUE))
    }
}

class ExternalStartPolicyTest {
    private val p = ExternalStartPolicy

    @Test
    fun `external devices cannot start playback when disabled but can resume what is playing`() {
        org.junit.Assert.assertFalse(p.allowsPlay(Caller.EXTERNAL, allowExternal = false, alreadyPlaying = false))
        org.junit.Assert.assertTrue(p.allowsPlay(Caller.EXTERNAL, allowExternal = false, alreadyPlaying = true))
        org.junit.Assert.assertTrue(p.allowsPlay(Caller.EXTERNAL, allowExternal = true, alreadyPlaying = false))
        org.junit.Assert.assertFalse(p.allowsResumption(Caller.EXTERNAL, allowExternal = false))
    }

    @Test
    fun `app, system controls and car screens are always allowed`() {
        listOf(Caller.APP, Caller.SYSTEM_UI, Caller.CAR_SCREEN).forEach {
            org.junit.Assert.assertTrue(p.allowsPlay(it, allowExternal = false, alreadyPlaying = false))
            org.junit.Assert.assertTrue(p.allowsResumption(it, allowExternal = false))
        }
    }
}

class PlaybackErrorsTest {
    @Test
    fun `errors map to problems the user can act on`() {
        val e = com.audio.nplayer.core.media.logic.PlaybackErrors
        assertEquals(com.audio.nplayer.core.model.PlaybackProblem.FILE_MISSING, e.classify(androidx.media3.common.PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND))
        assertEquals(com.audio.nplayer.core.model.PlaybackProblem.NO_ACCESS, e.classify(androidx.media3.common.PlaybackException.ERROR_CODE_IO_NO_PERMISSION))
        assertEquals(com.audio.nplayer.core.model.PlaybackProblem.UNSUPPORTED, e.classify(androidx.media3.common.PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED))
        assertEquals(com.audio.nplayer.core.model.PlaybackProblem.OTHER, e.classify(androidx.media3.common.PlaybackException.ERROR_CODE_UNSPECIFIED))
        org.junit.Assert.assertTrue(e.marksBookMissing(com.audio.nplayer.core.model.PlaybackProblem.FILE_MISSING))
        org.junit.Assert.assertFalse(e.marksBookMissing(com.audio.nplayer.core.model.PlaybackProblem.UNSUPPORTED))
    }
}

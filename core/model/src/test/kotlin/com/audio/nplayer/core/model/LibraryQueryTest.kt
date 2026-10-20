package com.audio.nplayer.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryQueryTest {

    private fun item(
        id: Long, title: String, author: String? = null, status: BookStatus = BookStatus.NOT_STARTED,
        lastPlayed: Long? = null, added: Long = 0, duration: Long = 1_000, position: Long = 0,
        favorite: Boolean = false, missing: Boolean = false, series: String? = null, seriesIndex: Float? = null,
        narrator: String? = null, genre: String? = null,
    ) = BookListItem(
        Book(id, title, author, narrator, series, seriesIndex, genre, null, null, "u$id", null, duration, added, lastPlayed, status, null, favorite, missing),
        position,
    )

    private val books = listOf(
        item(1, "Dune", "Frank Herbert", BookStatus.IN_PROGRESS, lastPlayed = 300, added = 1, duration = 9_000, position = 4_500, series = "Dune", seriesIndex = 1f),
        item(2, "Children of Dune", "Frank Herbert", BookStatus.NOT_STARTED, added = 3, duration = 8_000, series = "Dune", seriesIndex = 3f),
        item(3, "Dune Messiah", "frank herbert", BookStatus.FINISHED, lastPlayed = 100, added = 2, duration = 5_000, position = 5_000, series = "Dune", seriesIndex = 2f),
        item(4, "Émile", "Rousseau", BookStatus.IN_PROGRESS, lastPlayed = 200, added = 4, duration = 3_000, position = 300, favorite = true, narrator = "N. Reader", genre = "Philosophy"),
        item(5, "Lost Tapes", null, missing = true, added = 5),
    )

    @Test fun `filters by status and favourites`() {
        assertEquals(listOf(1L, 4L), LibraryQuery.filter(books, LibraryFilter.IN_PROGRESS).map { it.book.id })
        assertEquals(listOf(3L), LibraryQuery.filter(books, LibraryFilter.FINISHED).map { it.book.id })
        assertEquals(listOf(2L, 5L), LibraryQuery.filter(books, LibraryFilter.NOT_STARTED).map { it.book.id })
        assertEquals(listOf(4L), LibraryQuery.filter(books, LibraryFilter.FAVORITES).map { it.book.id })
        assertEquals(5, LibraryQuery.filter(books, LibraryFilter.ALL).size)
    }

    @Test fun `sorts with missing books last`() {
        assertEquals(listOf(1L, 4L, 3L, 2L, 5L), LibraryQuery.sort(books, LibrarySort.RECENTLY_PLAYED).map { it.book.id })
        assertEquals(listOf(4L, 2L, 3L, 1L, 5L), LibraryQuery.sort(books, LibrarySort.RECENTLY_ADDED).map { it.book.id })
        assertEquals(listOf(2L, 1L, 3L, 4L, 5L), LibraryQuery.sort(books, LibrarySort.TITLE).map { it.book.id })
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), LibraryQuery.sort(books, LibrarySort.DURATION).map { it.book.id })
        assertEquals(listOf(3L, 1L, 4L, 2L, 5L), LibraryQuery.sort(books, LibrarySort.PROGRESS).map { it.book.id })
    }

    @Test fun `author sort keeps series order inside an author`() {
        assertEquals(listOf(1L, 3L, 2L, 4L, 5L), LibraryQuery.sort(books, LibrarySort.AUTHOR).map { it.book.id })
    }

    @Test fun `continue listening is the last three in progress`() {
        assertEquals(listOf(1L, 4L), LibraryQuery.continueListening(books).map { it.book.id })
    }

    @Test fun `groups merge case variants and count books`() {
        val authors = LibraryQuery.groups(books, GroupKind.AUTHOR)
        assertEquals(listOf("Frank Herbert", "Rousseau"), authors.map { it.name })
        assertEquals(3, authors.first().bookCount)
        assertEquals(listOf("N. Reader"), LibraryQuery.groups(books, GroupKind.NARRATOR).map { it.name })
        assertEquals(listOf("Philosophy"), LibraryQuery.groups(books, GroupKind.GENRE).map { it.name })
    }

    @Test fun `series books are ordered by index`() {
        assertEquals(listOf(1L, 3L, 2L), LibraryQuery.booksIn(books, GroupKind.SERIES, "dune").map { it.book.id })
    }

    @Test fun `search is case and accent insensitive and matches every word`() {
        assertTrue(LibraryQuery.matches("Émile", "emile"))
        assertTrue(LibraryQuery.matches("Children of Dune", "dune child"))
        assertFalse(LibraryQuery.matches("Children of Dune", "dune messiah"))
        assertFalse(LibraryQuery.matches(null, "x"))
    }
}

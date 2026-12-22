package com.audio.nplayer.feature.home

import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.NowPlaying
import com.audio.nplayer.core.model.SleepStop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLogicTest {

    private val now = 100L * DAY

    private fun item(
        id: Long,
        status: BookStatus = BookStatus.NOT_STARTED,
        position: Long = 0,
        played: Long? = null,
        added: Long = now - DAY,
        series: String? = null,
        index: Float? = null,
        missing: Boolean = false,
    ) = BookListItem(
        Book(
            id = id, title = "Book $id", author = "A", narrator = null, series = series, seriesIndex = index, genre = null, year = null,
            description = null, rootUri = "content://$id", coverUri = null, totalDurationMs = 10 * HOUR, addedAt = added, lastPlayedAt = played,
            status = status, playbackSpeed = null, isFavorite = false, isMissing = missing,
        ),
        position,
    )

    private fun playing(id: Long, isPlaying: Boolean = false, position: Long = HOUR, ended: Boolean = false) = NowPlaying(
        bookId = id, bookTitle = "Book $id", author = "A", chapterTitle = "Ch", chapterIndex = 0, chapterCount = 3, coverUri = null,
        isPlaying = isPlaying, globalPositionMs = position, totalDurationMs = 10 * HOUR, speed = 1f, isEnded = ended,
    )

    @Test
    fun `empty library shows the add-first-book state`() {
        val content = HomeLogic.build(emptyList(), null, emptyList(), now)
        assertTrue(content.isEmpty)
        assertNull(content.hero)
    }

    @Test
    fun `loaded book is the hero with live position and play state`() {
        val books = listOf(item(1, BookStatus.IN_PROGRESS, position = 10, played = now - 10), item(2, BookStatus.IN_PROGRESS, played = now))
        val content = HomeLogic.build(books, playing(1, isPlaying = true, position = 2 * HOUR), emptyList(), now)
        val hero = content.hero!!
        assertEquals(1L, hero.item.book.id)
        assertTrue(hero.isLoaded)
        assertEquals(HeroAction.PAUSE, hero.action)
        assertEquals(2 * HOUR, hero.item.globalPositionMs)
        assertEquals(listOf(2L), content.alsoInProgress.map { it.book.id })

        assertEquals(HeroAction.RESUME, HomeLogic.build(books, playing(1), emptyList(), now).hero!!.action)
        assertEquals(HeroAction.START_AGAIN, HomeLogic.build(books, playing(1, ended = true), emptyList(), now).hero!!.action)
    }

    @Test
    fun `without a loaded book the last played unfinished book is the hero`() {
        val books = listOf(
            item(1, BookStatus.IN_PROGRESS, played = now - 3 * DAY),
            item(2, BookStatus.IN_PROGRESS, played = now - DAY),
            item(3, BookStatus.IN_PROGRESS, played = now, missing = true),
        )
        val content = HomeLogic.build(books, null, emptyList(), now)
        assertEquals(2L, content.hero!!.item.book.id)
        assertFalse(content.hero!!.isLoaded)
        assertEquals(listOf(1L), content.alsoInProgress.map { it.book.id })
        assertEquals(2, content.inProgressCount)
    }

    @Test
    fun `nothing started means the newest book with Start listening`() {
        val books = listOf(item(1, added = now - 5 * DAY), item(2, added = now - DAY))
        val hero = HomeLogic.build(books, null, emptyList(), now).hero!!
        assertEquals(2L, hero.item.book.id)
        assertTrue(hero.isFresh)
        assertEquals(HeroAction.PLAY, hero.action)
    }

    @Test
    fun `everything finished is all caught up`() {
        val books = listOf(item(1, BookStatus.FINISHED), item(2, BookStatus.FINISHED))
        val content = HomeLogic.build(books, null, emptyList(), now)
        assertNull(content.hero)
        assertTrue(content.allCaughtUp)
    }

    @Test
    fun `next in series is the first unstarted book after the last finished one`() {
        val books = listOf(
            item(1, BookStatus.FINISHED, series = "Saga", index = 1f, played = now),
            item(2, BookStatus.FINISHED, series = "Saga", index = 2f),
            item(3, series = "Saga", index = 3f),
            item(4, series = "Saga", index = 4f),
            item(5, series = "Other", index = 1f),
            item(6, BookStatus.FINISHED, series = "Busy", index = 1f),
            item(7, BookStatus.IN_PROGRESS, series = "Busy", index = 2f),
            item(8, series = "Busy", index = 3f),
        )
        val next = HomeLogic.nextInSeries(books)
        assertEquals(listOf(3L), next.map { it.item.book.id })
        assertEquals(3, next.single().position)
        assertEquals(4, next.single().total)
    }

    @Test
    fun `recently added keeps unstarted books from the last 30 days`() {
        val books = listOf(
            item(1, BookStatus.IN_PROGRESS, played = now),
            item(2, added = now - 2 * DAY),
            item(3, added = now - 40 * DAY),
            item(4, added = now - DAY),
        )
        val content = HomeLogic.build(books, null, emptyList(), now)
        assertEquals(listOf(4L, 2L), content.recentlyAdded.map { it.book.id })
    }

    @Test
    fun `recent bookmarks are the newest three with their books`() {
        val books = listOf(item(1, BookStatus.IN_PROGRESS, played = now), item(2))
        val marks = (1..5L).map { Bookmark(it, bookId = if (it == 5L) 99 else 1, fileId = 1, positionMs = it, globalPositionMs = it, title = null, note = null, createdAt = it) }
        val content = HomeLogic.build(books, null, marks, now)
        assertEquals(listOf(4L, 3L, 2L), content.recentBookmarks.map { it.bookmark.id })
    }

    @Test
    fun `dozed-off card offers the newest stop of a book that is still being read`() {
        val books = listOf(item(1, BookStatus.IN_PROGRESS), item(2, BookStatus.FINISHED), item(3, BookStatus.IN_PROGRESS))
        fun stop(book: Long, hoursAgo: Long, touched: Long = 0) = SleepStop(book, 0, touched, HOUR, now - hoursAgo * HOUR)
        assertEquals(1L, HomeLogic.dozedOff(listOf(stop(1, 8), stop(2, 2), stop(3, 30)), books, now)?.stop?.bookId)
        assertNull("just stopped", HomeLogic.dozedOff(listOf(stop(1, 0)), books, now))
        assertNull("days ago", HomeLogic.dozedOff(listOf(stop(1, 24 * 4)), books, now))
        assertNull("nothing to go back to", HomeLogic.dozedOff(listOf(SleepStop(1, HOUR, HOUR, HOUR, now - HOUR)), books, now))
    }

    @Test
    fun `segment ends follow chapter starts`() {
        val chapters = listOf(0L, 2 * HOUR, 6 * HOUR).mapIndexed { i, start -> Chapter(i.toLong(), 1, 1, "c$i", start, 0, start) }
        assertEquals(listOf(0.2f, 0.6f, 1f), HomeViewModel.segmentEnds(chapters, 10 * HOUR))
        assertTrue(HomeViewModel.segmentEnds(chapters.take(1), 10 * HOUR).isEmpty())
    }

    @Test
    fun `greeting follows the time of day`() {
        assertEquals(Greeting.MORNING, HomeViewModel.greetingFor(7))
        assertEquals(Greeting.AFTERNOON, HomeViewModel.greetingFor(13))
        assertEquals(Greeting.EVENING, HomeViewModel.greetingFor(21))
        assertEquals(Greeting.EVENING, HomeViewModel.greetingFor(2))
    }

    private companion object {
        const val HOUR = 3_600_000L
        const val DAY = 24 * HOUR
    }
}

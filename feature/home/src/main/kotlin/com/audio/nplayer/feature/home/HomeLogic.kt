package com.audio.nplayer.feature.home

import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.NowPlaying
import com.audio.nplayer.core.model.SleepStop

/** Sections below the hero card, in default order (Edit Home switches them off). */
enum class HomeSection { ALSO_IN_PROGRESS, NEXT_IN_SERIES, RECENTLY_ADDED, RECENT_BOOKMARKS }

/** What the hero's main pill says and does (redesign Appendix 1 §4.3). */
enum class HeroAction { RESUME, PAUSE, PLAY, START_AGAIN, TRY_AGAIN }

/** The book Home offers first. */
data class Hero(
    val item: BookListItem,
    /** The book is loaded in the player (mini player's book). */
    val isLoaded: Boolean,
    val action: HeroAction,
    /** Not started yet: the card says "Start listening". */
    val isFresh: Boolean,
)

/** "Book 3 of 5" in Next in your series. */
data class SeriesNext(val item: BookListItem, val position: Int, val total: Int)

data class BookmarkEntry(val bookmark: Bookmark, val book: BookListItem)

/** Everything Home lays out, built from plain data so it can be unit-tested. */
data class HomeContent(
    /** Nothing in the library at all → the "Add your first book" state. */
    val isEmpty: Boolean = false,
    /** Books exist but every one is finished → "You're all caught up". */
    val allCaughtUp: Boolean = false,
    val hero: Hero? = null,
    val alsoInProgress: List<BookListItem> = emptyList(),
    val nextInSeries: List<SeriesNext> = emptyList(),
    val recentlyAdded: List<BookListItem> = emptyList(),
    val recentBookmarks: List<BookmarkEntry> = emptyList(),
    val inProgressCount: Int = 0,
)

/** "Fell asleep?": the sleep timer stopped [title] and there are earlier places worth offering. */
data class DozedOff(val stop: SleepStop, val title: String)

object HomeLogic {
    const val MAX_IN_PROGRESS = 12
    const val MAX_SERIES = 8
    const val MAX_RECENT = 12
    const val MAX_BOOKMARKS = 3
    const val RECENT_DAYS = 30L
    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun build(books: List<BookListItem>, nowPlaying: NowPlaying?, bookmarks: List<Bookmark>, nowMs: Long): HomeContent {
        if (books.isEmpty()) return HomeContent(isEmpty = true)
        val present = books.filter { !it.book.isMissing }
        val inProgress = present.filter { it.book.status == BookStatus.IN_PROGRESS }
            .sortedByDescending { it.book.lastPlayedAt ?: Long.MIN_VALUE }
        val hero = hero(books, present, inProgress, nowPlaying)
        val heroId = hero?.item?.book?.id
        val byId = books.associateBy { it.book.id }
        return HomeContent(
            allCaughtUp = hero == null && present.isNotEmpty() && present.all { it.book.status == BookStatus.FINISHED },
            hero = hero,
            alsoInProgress = inProgress.filter { it.book.id != heroId }.take(MAX_IN_PROGRESS),
            nextInSeries = nextInSeries(present).filter { it.item.book.id != heroId }.take(MAX_SERIES),
            recentlyAdded = present
                .filter { it.book.status == BookStatus.NOT_STARTED && it.globalPositionMs == 0L && nowMs - it.book.addedAt <= RECENT_DAYS * DAY_MS }
                .filter { it.book.id != heroId }
                .sortedByDescending { it.book.addedAt }
                .take(MAX_RECENT),
            recentBookmarks = bookmarks.sortedByDescending { it.createdAt }
                .mapNotNull { b -> byId[b.bookId]?.let { BookmarkEntry(b, it) } }
                .take(MAX_BOOKMARKS),
            inProgressCount = inProgress.size,
        )
    }

    /** The newest sleep-timer stop still worth offering, unless its book is finished or gone. */
    fun dozedOff(stops: List<SleepStop>, books: List<BookListItem>, nowMs: Long): DozedOff? =
        stops.filter { it.isOfferedAt(nowMs) }.sortedByDescending { it.stoppedAt }.firstNotNullOfOrNull { stop ->
            books.firstOrNull { it.book.id == stop.bookId && !it.book.isMissing && it.book.status != BookStatus.FINISHED }
                ?.let { DozedOff(stop, it.book.title) }
        }

    /** Loaded book; else the last played unfinished one; else the newest unstarted one. */
    private fun hero(all: List<BookListItem>, present: List<BookListItem>, inProgress: List<BookListItem>, now: NowPlaying?): Hero? {
        val loaded = now?.let { n -> all.firstOrNull { it.book.id == n.bookId } }
        if (loaded != null && now != null) {
            val live = loaded.copy(globalPositionMs = now.globalPositionMs)
            val action = when {
                now.problem != null -> HeroAction.TRY_AGAIN
                now.isPlaying -> HeroAction.PAUSE
                now.isEnded || loaded.book.status == BookStatus.FINISHED -> HeroAction.START_AGAIN
                else -> HeroAction.RESUME
            }
            return Hero(live, isLoaded = true, action = action, isFresh = false)
        }
        inProgress.firstOrNull()?.let { return Hero(it, isLoaded = false, action = HeroAction.RESUME, isFresh = false) }
        present.filter { it.book.status == BookStatus.NOT_STARTED }
            .maxByOrNull { it.book.addedAt }
            ?.let { return Hero(it, isLoaded = false, action = HeroAction.PLAY, isFresh = true) }
        return null
    }

    /** For every series: the first unstarted book after the highest finished one. */
    fun nextInSeries(books: List<BookListItem>): List<SeriesNext> =
        books.filter { !it.book.series.isNullOrBlank() }
            .groupBy { it.book.series!!.trim().lowercase() }
            .mapNotNull { (_, list) ->
                val ordered = list.sortedWith(compareBy<BookListItem> { it.book.seriesIndex ?: Float.MAX_VALUE }.thenBy { it.book.title })
                val lastFinished = ordered.indexOfLast { it.book.status == BookStatus.FINISHED }
                if (lastFinished < 0) return@mapNotNull null
                val nextIndex = (lastFinished + 1 until ordered.size).firstOrNull { ordered[it].book.status == BookStatus.NOT_STARTED }
                    ?: return@mapNotNull null
                // Skip series where a later book is already in progress (that one shows in Also in progress).
                if (ordered.drop(lastFinished + 1).any { it.book.status == BookStatus.IN_PROGRESS }) return@mapNotNull null
                SeriesNext(ordered[nextIndex], position = nextIndex + 1, total = ordered.size)
            }
            .sortedByDescending { s -> books.filter { it.book.series.equals(s.item.book.series, true) }.maxOf { it.book.lastPlayedAt ?: 0L } }
}

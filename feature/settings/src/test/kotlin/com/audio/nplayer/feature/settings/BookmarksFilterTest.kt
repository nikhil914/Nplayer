package com.audio.nplayer.feature.settings

import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.feature.settings.bookmarks.BookmarkFilter
import com.audio.nplayer.feature.settings.bookmarks.BookmarkGroup
import com.audio.nplayer.feature.settings.bookmarks.BookmarksViewModel
import com.audio.nplayer.feature.settings.bookmarks.exportText
import org.junit.Assert.assertEquals
import org.junit.Test

class BookmarksFilterTest {

    private fun bm(id: Long, book: Long, title: String? = null, note: String? = null, at: Long = id) =
        Bookmark(id, book, fileId = 0, positionMs = 0, globalPositionMs = id * 60_000, title = title, note = note, createdAt = at)

    private val all = listOf(
        bm(1, 10, title = "Storm", note = "the lighthouse scene"),
        bm(2, 10),
        bm(3, 20, title = "Chapter 4"),
    )
    private val titles = mapOf(10L to "Harbour Lights", 20L to "Deep Field")

    private fun filter(q: String = "", f: BookmarkFilter = BookmarkFilter.ALL, loaded: Long? = null) =
        BookmarksViewModel.filterBookmarks(all, q, f, loaded) { titles[it] }.map { it.id }

    @Test fun allKeepsEverything() = assertEquals(listOf(1L, 2L, 3L), filter())

    @Test fun withNotesKeepsOnlyNoted() = assertEquals(listOf(1L), filter(f = BookmarkFilter.WITH_NOTES))

    @Test fun thisBookKeepsTheLoadedBook() = assertEquals(listOf(3L), filter(f = BookmarkFilter.THIS_BOOK, loaded = 20))

    @Test fun searchMatchesTitleNoteAndBookTitle() {
        assertEquals(listOf(1L), filter("LIGHTHOUSE"))
        assertEquals(listOf(1L, 2L), filter("harbour"))
        assertEquals(listOf(3L), filter("chapter"))
    }

    @Test fun exportListsBooksAndNotes() {
        val text = exportText(listOf(BookmarkGroup(10, "Harbour Lights", "A. Writer", listOf(all[1], all[0]))))
        assertEquals("Harbour Lights — A. Writer\n• 1:00  Storm\n    the lighthouse scene\n• 2:00\n", text)
    }
}

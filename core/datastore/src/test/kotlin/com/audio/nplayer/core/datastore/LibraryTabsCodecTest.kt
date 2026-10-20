package com.audio.nplayer.core.datastore

import com.audio.nplayer.core.model.LibraryTab
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryTabsCodecTest {
    @Test
    fun `missing value means all tabs in default order`() {
        assertEquals(LibraryTab.Default, LibraryTabsCodec.decode(null))
    }

    @Test
    fun `round trip keeps order and hidden tabs`() {
        val tabs = listOf(LibraryTab.BOOKS, LibraryTab.SERIES, LibraryTab.AUTHORS)
        assertEquals(tabs, LibraryTabsCodec.decode(LibraryTabsCodec.encode(tabs)))
    }

    @Test
    fun `books is forced first and unknown names are dropped`() {
        assertEquals(listOf(LibraryTab.BOOKS, LibraryTab.FILES), LibraryTabsCodec.decode("FILES,PODCASTS,BOOKS,FILES"))
    }
}

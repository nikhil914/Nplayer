package com.audio.nplayer.widget

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.audio.nplayer.core.media.PlaybackSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetStateTest {

    private val snapshot = PlaybackSnapshot(
        bookId = 7, bookTitle = "The Long Voyage", author = "A. Writer", chapterTitle = "The Storm",
        coverUri = "file:///covers/7.jpg", isPlaying = true, progress = 0.4f, skipBackSeconds = 10, skipForwardSeconds = 45,
    )

    @Test
    fun `snapshot round-trips through widget preferences`() {
        val prefs = mutablePreferencesOf()
        WidgetState.write(prefs, snapshot)
        assertEquals(snapshot, WidgetState.read(prefs))
    }

    @Test
    fun `optional fields are cleared when they disappear`() {
        val prefs = mutablePreferencesOf()
        WidgetState.write(prefs, snapshot)
        WidgetState.write(prefs, snapshot.copy(chapterTitle = null, coverUri = null))
        assertNull(WidgetState.read(prefs)!!.chapterTitle)
        assertNull(WidgetState.read(prefs)!!.coverUri)
    }

    @Test
    fun `unloading keeps the last book but shows it paused`() {
        val prefs = mutablePreferencesOf()
        WidgetState.write(prefs, snapshot)
        WidgetState.write(prefs, null)
        val read = WidgetState.read(prefs)!!
        assertEquals("The Long Voyage", read.bookTitle)
        assertFalse(read.isPlaying)
    }

    @Test
    fun `empty widget has no state and initials are short`() {
        assertNull(WidgetState.read(mutablePreferencesOf()))
        assertEquals("TL", "The Long Voyage".initials())
        assertEquals("D", "Dune".initials())
    }
}

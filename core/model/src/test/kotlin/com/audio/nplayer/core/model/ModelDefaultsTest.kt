package com.audio.nplayer.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ModelDefaultsTest {

    @Test
    fun `display settings default to following the system`() {
        val settings = DisplaySettings()
        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertFalse(settings.trueBlack)
        assertFalse(settings.dynamicColor)
    }

    @Test
    fun `library tabs default to spec order`() {
        assertEquals(
            listOf("BOOKS", "AUTHORS", "NARRATORS", "SERIES", "GENRES", "FOLDERS", "COLLECTIONS", "FILES"),
            LibraryTab.Default.map { it.name },
        )
    }

    @Test
    fun `chapter end is start plus duration on the global timeline`() {
        val chapter = Chapter(1, 1, 1, "One", startMsInFile = 0, durationMs = 5_000, globalStartMs = 10_000)
        assertEquals(15_000, chapter.globalEndMs)
    }
}

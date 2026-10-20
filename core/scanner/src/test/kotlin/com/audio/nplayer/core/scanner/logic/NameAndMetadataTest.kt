package com.audio.nplayer.core.scanner.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NameAndMetadataTest {

    @Test fun `file names are cleaned for chapter titles`() {
        assertEquals("The Harbour Lights", NameCleaner.cleanFileName("01 - The_Harbour_Lights.mp3"))
        assertEquals("Prologue", NameCleaner.cleanFileName("Track 03. Prologue.m4a"))
        assertEquals("07", NameCleaner.cleanFileName("07.mp3"))
        assertEquals("1984", NameCleaner.cleanFileName("1984.mp3"))
    }

    @Test fun `folder name author - title`() {
        assertEquals("Frank Herbert" to "Dune", NameCleaner.parseFolderName("Frank Herbert - Dune"))
        assertEquals(null to "Dune", NameCleaner.parseFolderName("Dune"))
        assertEquals("A" to "B - C", NameCleaner.parseFolderName("A - B - C"))
        assertEquals("Author" to "Title", NameCleaner.parseFolderName("Author - Title.m4b"))
    }

    @Test fun `tags win over the folder name and placeholders are ignored`() {
        val meta = BookMetadataResolver.resolve(
            "Folder Author - Folder Title",
            isSingleFile = false,
            tags = listOf(
                FileTags(album = "Real Title", artist = "Unknown Artist", albumArtist = "Real Author", composer = "Narrator"),
                FileTags(album = "Real Title", albumArtist = "Real Author"),
            ),
        )
        assertEquals("Real Title", meta.title)
        assertEquals("Real Author", meta.author)
        assertEquals("Narrator", meta.narrator)
    }

    @Test fun `folder name is the fallback`() {
        val meta = BookMetadataResolver.resolve("Folder Author - Folder Title", isSingleFile = false, tags = listOf(FileTags(artist = "<unknown>")))
        assertEquals("Folder Title", meta.title)
        assertEquals("Folder Author", meta.author)
        assertNull(meta.narrator)
    }

    @Test fun `single file uses its title tag when there is no album`() {
        val meta = BookMetadataResolver.resolve("x.m4b", isSingleFile = true, tags = listOf(FileTags(title = "Whole Book", artist = "Writer")))
        assertEquals("Whole Book", meta.title)
        assertEquals("Writer", meta.author)
    }

    private data class F(override val relativePath: String, override val trackNumber: Int?, override val discNumber: Int? = null) : OrderableFile

    @Test fun `numbered names keep natural order`() {
        val files = listOf(F("10.mp3", 1), F("2.mp3", 2))
        assertEquals(listOf("2.mp3", "10.mp3"), FileOrdering.order(files).map { it.relativePath })
    }

    @Test fun `ambiguous names fall back to disc and track numbers`() {
        val files = listOf(F("Beginning.mp3", 1, 1), F("End.mp3", 2, 2), F("Middle.mp3", 2, 1))
        assertEquals(listOf("Beginning.mp3", "Middle.mp3", "End.mp3"), FileOrdering.order(files).map { it.relativePath })
    }

    @Test fun `ambiguous names without track numbers stay natural`() {
        val files = listOf(F("b.mp3", null), F("a.mp3", 1))
        assertEquals(listOf("a.mp3", "b.mp3"), FileOrdering.order(files).map { it.relativePath })
    }
}

package com.audio.nplayer.core.scanner.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookDetectorTest {

    private fun file(name: String, mime: String? = null) = ScanNode("f:$name", name, isDirectory = false, mimeType = mime)
    private fun dir(name: String, vararg children: ScanNode) = ScanNode("d:$name", name, isDirectory = true, children = children.toList())
    private fun root(vararg children: ScanNode) = dir("root", *children)

    @Test fun `each subfolder with audio is one book`() {
        val books = BookDetector.detect(root(dir("Book B", file("1.mp3")), dir("Book A", file("1.mp3"), file("2.mp3"))))
        assertEquals(listOf("Book A", "Book B"), books.map { it.name })
        assertEquals(2, books[0].files.size)
        assertFalse(books[0].isSingleFile)
    }

    @Test fun `audio file directly in root is a single-file book`() {
        val books = BookDetector.detect(root(file("Dune.m4b"), file("notes.txt")))
        assertEquals(1, books.size)
        assertTrue(books[0].isSingleFile)
        assertEquals("f:Dune.m4b", books[0].sourceUri)
    }

    @Test fun `disc subfolders merge into the parent book in natural order`() {
        val book = BookDetector.detect(
            root(dir("Epic", dir("CD10", file("01.mp3")), dir("CD2", file("02.mp3"), file("01.mp3")), dir("CD1", file("10.mp3"), file("2.mp3")))),
        ).single()
        assertEquals(listOf("CD1/2.mp3", "CD1/10.mp3", "CD2/01.mp3", "CD2/02.mp3", "CD10/01.mp3"), book.files.map { it.relativePath })
    }

    @Test fun `folder with direct audio merges any nested folders`() {
        val book = BookDetector.detect(root(dir("Book", file("01.mp3"), dir("Bonus", file("extra.mp3"))))).single()
        assertEquals(listOf("01.mp3", "Bonus/extra.mp3"), book.files.map { it.relativePath })
    }

    @Test fun `grouping folder of books yields one book per subfolder`() {
        val books = BookDetector.detect(root(dir("Jane Author", dir("First Novel", file("1.mp3")), dir("Second Novel", file("1.mp3")))))
        assertEquals(listOf("First Novel", "Second Novel"), books.map { it.name })
    }

    @Test fun `folders without audio, hidden files and playlists are ignored`() {
        val books = BookDetector.detect(
            root(dir("Empty", file("cover.jpg")), dir("Book", file(".hidden.mp3"), file("list.m3u", "audio/x-mpegurl"), file("a.mp3")), file(".trash.mp3")),
        )
        assertEquals(1, books.size)
        assertEquals(listOf("a.mp3"), books.single().files.map { it.relativePath })
    }

    @Test fun `audio detected by mime when extension is unknown`() {
        val book = BookDetector.detect(root(dir("Book", file("track", mime = "audio/mpeg")))).single()
        assertEquals(1, book.files.size)
    }

    @Test fun `folder images are cover candidates`() {
        val book = BookDetector.detect(root(dir("Book", file("a.mp3"), file("cover.JPG"), dir("Scans", file("p1.jpg"))))).single()
        assertEquals(listOf("cover.JPG"), book.images.map { it.name })
    }

    @Test fun `disc-like folder names`() {
        listOf("CD1", "CD 2", "Disc 3", "disk_04", "Part 1", "01", "Vol. 2", "Part 1 - The Beginning").forEach {
            assertTrue(it, BookDetector.isDiscLike(it))
        }
        listOf("The Hobbit", "Book Two", "Bonus Material").forEach { assertFalse(it, BookDetector.isDiscLike(it)) }
    }
}

package com.audio.nplayer.core.scanner.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.system.measureTimeMillis

/**
 * Hardening: book detection over a 500-book / 20 000-file library must stay well inside the
 * scan budget (the full scan target is < 60 s on a device; detection is a small part of it).
 */
class LargeLibraryTest {

    private fun file(path: String) = ScanNode("f:$path", path.substringAfterLast('/'), isDirectory = false)
    private fun dir(path: String, children: List<ScanNode>) = ScanNode("d:$path", path.substringAfterLast('/'), isDirectory = true, children = children)

    /** 100 authors × 5 books; every other book split into 4 discs; 40 files per book. */
    private fun library(): ScanNode = dir(
        "root",
        (1..100).map { a ->
            dir(
                "root/Author $a",
                (1..5).map { b ->
                    val book = "root/Author $a/Book $b"
                    if (b % 2 == 0) {
                        dir(book, (1..4).map { d -> dir("$book/CD$d", (1..10).map { f -> file("$book/CD$d/Track $f.mp3") }) })
                    } else {
                        dir(book, (1..40).map { f -> file("$book/$f - Chapter.mp3") } + file("$book/cover.jpg"))
                    }
                },
            )
        },
    )

    @Test
    fun `500 books with 20000 files are detected quickly and correctly`() {
        val root = library()
        BookDetector.detect(root) // warm-up (JIT)
        lateinit var books: List<BookCandidate>
        val ms = measureTimeMillis { books = BookDetector.detect(root) }
        assertEquals(500, books.size)
        assertEquals(20_000, books.sumOf { it.files.size })
        assertTrue(books.all { it.files.size == 40 })
        // Disc books keep natural order across CD folders.
        val disc = books.first { it.name == "Book 2" }
        assertEquals("CD1/Track 1.mp3", disc.files.first().relativePath)
        assertEquals("CD4/Track 10.mp3", disc.files.last().relativePath)
        assertTrue("detection took $ms ms", ms < 2_000)
    }
}

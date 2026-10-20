package com.audio.nplayer.core.scanner.logic

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterBuilderTest {

    private val untitled = { n: Int -> "Chapter $n" }

    @Test fun `file-based chapters run back to back on the global timeline`() {
        val chapters = ChapterBuilder.build(
            listOf(FileChapterInput(1, 60_000, emptyList(), "One"), FileChapterInput(2, 30_000, emptyList(), "Two")),
            untitled,
        )
        assertEquals(listOf(0L, 60_000L), chapters.map { it.globalStartMs })
        assertEquals(listOf(60_000L, 30_000L), chapters.map { it.durationMs })
        assertEquals(listOf("One", "Two"), chapters.map { it.title })
    }

    @Test fun `embedded chapters are offset by preceding files`() {
        val chapters = ChapterBuilder.build(
            listOf(
                FileChapterInput(1, 10_000, emptyList(), "Intro"),
                FileChapterInput(2, 100_000, listOf(RawChapter(0, null, "A"), RawChapter(40_000, null, "B")), "file2"),
            ),
            untitled,
        )
        assertEquals(listOf("Intro", "A", "B"), chapters.map { it.title })
        assertEquals(listOf(0L, 10_000L, 50_000L), chapters.map { it.globalStartMs })
        assertEquals(listOf(10_000L, 40_000L, 60_000L), chapters.map { it.durationMs })
        assertEquals(listOf(0L, 0L, 40_000L), chapters.map { it.startMsInFile })
    }

    @Test fun `embedded chapters are sorted, deduplicated, clipped and start at zero`() {
        val chapters = ChapterBuilder.build(
            listOf(
                FileChapterInput(
                    1, 100_000,
                    listOf(RawChapter(50_000, null, "Two"), RawChapter(1_500, null, "One"), RawChapter(50_000, null, "Dup"), RawChapter(150_000, null, "Past end")),
                    "f",
                ),
            ),
            untitled,
        )
        assertEquals(listOf("One", "Two"), chapters.map { it.title })
        assertEquals(listOf(0L, 50_000L), chapters.map { it.startMsInFile })
    }

    @Test fun `blank embedded titles get numbered names`() {
        val chapters = ChapterBuilder.build(listOf(FileChapterInput(1, 20_000, listOf(RawChapter(0, null, " "), RawChapter(10_000, null, null)), "f")), untitled)
        assertEquals(listOf("Chapter 1", "Chapter 2"), chapters.map { it.title })
    }
}

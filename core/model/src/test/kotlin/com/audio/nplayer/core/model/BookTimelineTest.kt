package com.audio.nplayer.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class BookTimelineTest {

    private val timeline = BookTimeline(listOf(60_000, 30_000, 0, 90_000))

    @Test fun `total is the sum of files`() = assertEquals(180_000, timeline.totalDurationMs)

    @Test fun `file position maps to global`() {
        assertEquals(0, timeline.toGlobal(0, 0))
        assertEquals(75_000, timeline.toGlobal(1, 15_000))
        assertEquals(100_000, timeline.toGlobal(3, 10_000))
    }

    @Test fun `global maps back to file position`() {
        assertEquals(BookTimeline.FilePosition(0, 59_999), timeline.toFilePosition(59_999))
        assertEquals(BookTimeline.FilePosition(1, 0), timeline.toFilePosition(60_000))
        // A zero-length file is never selected; its start belongs to the next real file.
        assertEquals(BookTimeline.FilePosition(3, 0), timeline.toFilePosition(90_000))
        assertEquals(BookTimeline.FilePosition(3, 90_000), timeline.toFilePosition(180_000))
    }

    @Test fun `round trip is lossless at every file boundary`() {
        for (g in listOf(0L, 1L, 59_999L, 60_000L, 89_999L, 90_000L, 179_999L)) {
            val p = timeline.toFilePosition(g)
            assertEquals(g, timeline.toGlobal(p.fileIndex, p.positionMs))
        }
    }

    @Test fun `out of range positions are clamped`() {
        assertEquals(BookTimeline.FilePosition(0, 0), timeline.toFilePosition(-5))
        assertEquals(BookTimeline.FilePosition(3, 90_000), timeline.toFilePosition(10_000_000))
        assertEquals(90_000, timeline.toGlobal(1, 99_999))
    }

    @Test fun `chapter lookup by global position`() {
        val chapters = listOf(0L, 60_000L, 100_000L).mapIndexed { i, s -> Chapter(i.toLong(), 1, 1, "c$i", 0, 1, s) }
        assertEquals(0, chapters.indexAtGlobal(0))
        assertEquals(0, chapters.indexAtGlobal(59_999))
        assertEquals(1, chapters.indexAtGlobal(60_000))
        assertEquals(2, chapters.indexAtGlobal(500_000))
        assertEquals(-1, emptyList<Chapter>().indexAtGlobal(5))
    }
}

package com.audio.nplayer.core.scanner.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NaturalOrderTest {

    private fun sorted(vararg s: String) = s.sortedWith(NaturalOrder)

    @Test fun `2 sorts before 10`() = assertEquals(listOf("2.mp3", "10.mp3"), sorted("10.mp3", "2.mp3"))

    @Test fun `numbers inside words compare numerically`() =
        assertEquals(listOf("Chapter 1", "Chapter 2", "Chapter 9", "Chapter 10", "Chapter 11"), sorted("Chapter 10", "Chapter 2", "Chapter 11", "Chapter 1", "Chapter 9"))

    @Test fun `zero padded and unpadded interleave by value`() =
        assertEquals(listOf("01", "2", "003", "10"), sorted("10", "003", "2", "01"))

    @Test fun `case insensitive`() = assertEquals(listOf("alpha", "Beta", "gamma"), sorted("gamma", "Beta", "alpha"))

    @Test fun `multiple digit runs`() =
        assertEquals(listOf("Disc 1 Track 2", "Disc 1 Track 10", "Disc 2 Track 1"), sorted("Disc 2 Track 1", "Disc 1 Track 10", "Disc 1 Track 2"))

    @Test fun `prefix sorts first`() = assertEquals(listOf("Part", "Part 1"), sorted("Part 1", "Part"))

    @Test fun `huge numbers do not overflow`() =
        assertEquals(listOf("99999999999999999999", "100000000000000000000"), sorted("100000000000000000000", "99999999999999999999"))

    @Test fun `ties on value are still a total order`() {
        assertTrue(NaturalOrder.compare("01", "1") != 0)
        assertEquals(-NaturalOrder.compare("01", "1").coerceIn(-1, 1), NaturalOrder.compare("1", "01").coerceIn(-1, 1))
    }

    @Test fun `paths compare segment by segment`() =
        assertEquals(
            listOf("CD1/02.mp3", "CD1/10.mp3", "CD2/01.mp3", "CD10/01.mp3"),
            listOf("CD10/01.mp3", "CD2/01.mp3", "CD1/10.mp3", "CD1/02.mp3").sortedWith(NaturalOrder.paths),
        )
}

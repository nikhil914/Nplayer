package com.audio.nplayer.core.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteRulesTest {
    private fun part(id: String, album: String?, parent: String?, track: Int, ms: Long = 60_000, pos: Long = 0, played: Boolean = false, last: Long = 0) =
        JellyfinGrouping.Part(id, "File $id", album, parent, 0, track, ms, null, null, null, null, emptyList(), pos, played, last, hasImage = false)

    @Test
    fun `jellyfin files of one album in one folder become one book, in track order`() {
        val groups = JellyfinGrouping.group(
            listOf(part("b", "Dune", "f1", 2), part("a", "Dune", "f1", 1), part("x", null, "f1", 1), part("y", "Other", "f2", 1)),
        )
        assertEquals(3, groups.size)
        assertEquals(listOf("a", "b"), groups.first { it.size == 2 }.map { it.id })
    }

    @Test
    fun `jellyfin progress comes from the most recently played file`() {
        val group = listOf(part("a", "B", "f", 1, played = true, last = 100), part("b", "B", "f", 2, pos = 5_000, last = 200), part("c", "B", "f", 3))
        val starts = listOf(0L, 60_000, 120_000, 180_000)
        assertEquals(RemoteProgress(65_000, finished = false, updatedAt = 200), JellyfinGrouping.progress(group, starts))
        val done = listOf(part("a", "B", "f", 1, played = true, last = 300))
        assertEquals(RemoteProgress(60_000, finished = true, updatedAt = 300), JellyfinGrouping.progress(done, listOf(0L, 60_000)))
        assertNull(JellyfinGrouping.progress(listOf(part("a", "B", "f", 1)), listOf(0L, 60_000)))
    }

    @Test
    fun `global position maps to a file and offset`() {
        val files = listOf(RemoteFile("1", "a", "u", 1_000, null), RemoteFile("2", "b", "u", 2_000, null))
        assertEquals(0 to 500L, ProgressUpdate("k", files, 500, false, true).fileAndOffset())
        assertEquals(1 to 500L, ProgressUpdate("k", files, 1_500, false, true).fileAndOffset())
        assertEquals(1 to 2_500L, ProgressUpdate("k", files, 3_500, false, true).fileAndOffset()) // past the end stays in the last file
    }

    @Test
    fun `series names with numbers are split`() {
        assertEquals("The Expanse" to 3f, SeriesNames.split("The Expanse #3"))
        assertEquals("Discworld" to 12f, SeriesNames.split("Discworld, Book 12"))
        assertEquals("Mistborn" to 1.5f, SeriesNames.split("Mistborn #1.5, Cosmere #4"))
        assertEquals("Standalone" to null, SeriesNames.split("Standalone"))
        assertEquals(null to null, SeriesNames.split("  "))
    }

    @Test
    fun `base urls are normalised`() {
        assertEquals("http://192.168.1.5:8096", Http.normalizeBaseUrl(" 192.168.1.5:8096/ "))
        assertEquals("https://abs.example.com", Http.normalizeBaseUrl("https://abs.example.com/"))
        assertEquals("http://abs.example.com", Http.normalizeBaseUrl("http://abs.example.com"))
        assertEquals("https://abs.example.com:13378", Http.normalizeBaseUrl("abs.example.com:13378"))
        assertEquals("http://10.0.0.2:13378", Http.normalizeBaseUrl("10.0.0.2:13378"))
        assertEquals("http://172.20.1.1", Http.normalizeBaseUrl("172.20.1.1"))
        assertEquals("https://172.40.1.1", Http.normalizeBaseUrl("172.40.1.1"))
        assertEquals("http://nas:8096", Http.normalizeBaseUrl("nas:8096"))
        assertEquals("http://jellyfin.local:8096", Http.normalizeBaseUrl("jellyfin.local:8096"))
        assertEquals("http://100.101.102.103:8096", Http.normalizeBaseUrl("100.101.102.103:8096"))
    }
}

package com.audio.nplayer.core.media.queue

import org.junit.Assert.assertEquals
import org.junit.Test

class QueuePlanTest {

    private val ids = listOf(10L, 20L, 30L)
    private val durations = listOf(60_000L, 30_000L, 90_000L)

    @Test fun `no saved position starts at the beginning`() =
        assertEquals(StartPoint(0, 0), QueuePlan.startPoint(ids, durations, null, null, null))

    @Test fun `saved file and offset are restored exactly`() =
        assertEquals(StartPoint(1, 12_345), QueuePlan.startPoint(ids, durations, 20, 12_345, 72_345))

    @Test fun `offset past the end of the file is clamped`() =
        assertEquals(StartPoint(1, 30_000), QueuePlan.startPoint(ids, durations, 20, 99_999, null))

    @Test fun `unknown saved file falls back to the global position`() =
        assertEquals(StartPoint(2, 5_000), QueuePlan.startPoint(ids, durations, 99, 1, 95_000))

    @Test fun `file starts are cumulative`() =
        assertEquals(listOf(0L, 60_000L, 90_000L), QueuePlan.fileStarts(durations))
}

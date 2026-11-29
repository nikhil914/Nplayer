package com.audio.nplayer.core.media.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedTest {
    @Test fun `steppers walk the one ladder`() {
        assertEquals(1.1f, Speed.stepUp(1.0f), 0.0001f)
        assertEquals(1.25f, Speed.stepUp(1.1f), 0.0001f)
        assertEquals(2.5f, Speed.stepUp(2.0f), 0.0001f)
        assertEquals(1.25f, Speed.stepUp(1.15f), 0.0001f)
        assertEquals(1.0f, Speed.stepDown(1.1f), 0.0001f)
        assertEquals(0.75f, Speed.stepDown(1.0f), 0.0001f)
        assertEquals(Speed.MIN, Speed.stepDown(0.75f), 0.0001f)
        assertEquals(Speed.MAX, Speed.stepUp(3.0f), 0.0001f)
    }

    @Test fun `detents are the short cycle`() {
        assertTrue(Speed.isDetent(1.5f))
        assertTrue(Speed.isDetent(Speed.normalize(1.25f)))
        assertFalse(Speed.isDetent(1.35f))
    }

    @Test fun `ladder and chips`() {
        assertEquals(listOf(0.75f, 1.0f, 1.1f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f), Speed.LADDER)
        assertEquals(6, Speed.CHIPS.size)
    }
}

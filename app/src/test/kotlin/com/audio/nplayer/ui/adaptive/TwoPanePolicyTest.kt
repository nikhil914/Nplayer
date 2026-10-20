package com.audio.nplayer.ui.adaptive

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TwoPanePolicyTest {

    @Test
    fun `phones stay single pane in portrait`() {
        listOf(360f to 800f, 393f to 852f, 412f to 915f, 480f to 1040f).forEach { (w, h) ->
            assertFalse("$w x $h", TwoPanePolicy.useTwoPane(w, h))
        }
    }

    @Test
    fun `phones stay single pane in landscape, even very wide ones`() {
        listOf(800f to 360f, 915f to 412f, 932f to 430f, 1040f to 480f - 1f).forEach { (w, h) ->
            assertFalse("$w x $h", TwoPanePolicy.useTwoPane(w, h))
        }
    }

    @Test
    fun `unfolded foldables and small tablets in portrait stay single pane`() {
        listOf(673f to 841f, 600f to 960f, 800f to 1280f).forEach { (w, h) ->
            assertFalse("$w x $h", TwoPanePolicy.useTwoPane(w, h))
        }
    }

    @Test
    fun `large windows get list and detail`() {
        listOf(840f to 480f, 1280f to 800f, 1194f to 834f).forEach { (w, h) ->
            assertTrue("$w x $h", TwoPanePolicy.useTwoPane(w, h))
        }
    }
}

package com.audio.nplayer.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Now Playing stage keeps its contrast for any cover (Appendix 3 §3.7, fixes C7): the
 * gradient uses absolute tones, so bright, pale, grey or neon covers all give a dark stage.
 */
class StageColorsTest {

    private val covers = listOf(
        Color.White, Color.Black, Color(0xFFFFEB3B), Color(0xFF00E5FF), Color(0xFFFF1744),
        Color(0xFF808080), Color(0xFFF5E6C8), Color(0xFF1B5E20), Color(0xFF3D5AFE), Color(0xFFFF9466),
    )

    @Test
    fun gradientStopsHitTheirTones() {
        covers.forEach { cover ->
            val s = stageColors(cover)
            assertEquals("top for $cover", StageDefaults.TONE_TOP, toneOf(s.top), 1.0)
            assertEquals("mid for $cover", StageDefaults.TONE_MID, toneOf(s.mid), 1.0)
            assertEquals("bottom for $cover", StageDefaults.TONE_BOTTOM, toneOf(s.bottom), 1.0)
        }
    }

    @Test
    fun stageTextPassesOnEveryStop() {
        covers.forEach { cover ->
            val s = stageColors(cover)
            listOf(s.top, s.mid, s.bottom).forEach { bg ->
                assertTrue("white on $bg ($cover)", ChapterContrast.ratio(s.content, bg) >= 7f)
                assertTrue("muted on $bg ($cover)", ChapterContrast.ratio(s.muted, bg) >= 4.5f)
            }
        }
    }

    @Test
    fun playGlyphReadsOnTheWhiteDisc() {
        covers.forEach { cover ->
            val s = stageColors(cover)
            assertTrue("play icon for $cover", ChapterContrast.ratio(s.playIcon, s.played) >= 9f)
        }
    }

    @Test
    fun pillAndAccentPass() {
        val s = stageColors(Color(0xFF3D5AFE))
        assertTrue(ChapterContrast.ratio(s.onPill, s.pill) >= 4.5f)
        assertTrue(ChapterContrast.ratio(s.pillAction, s.pill) >= 4.5f)
        assertTrue(ChapterContrast.ratio(s.accent, s.mid) >= 4.5f)
    }

    @Test
    fun blackStageIsBlack() {
        val s = stageColors(Color(0xFFFFEB3B), black = true)
        assertTrue(s.isBlack)
        assertEquals(Color.Black, s.top)
        assertEquals(Color.Black, s.bottom)
    }

    @Test
    fun chromaIsClamped() {
        // A neon cover keeps its hue but not its neon: tone 24 sRGB colours stay dim.
        val top = stageColors(Color(0xFF00FF00)).top
        assertTrue(top.green > top.red && top.green > top.blue)
        assertTrue(top.green < 0.45f)
    }
}

package com.audio.nplayer.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every text/surface pair of Appendix 3 §11 against every static [ChapterColors] variant
 * (light, dark, true black × standard, medium, high contrast). Fails below threshold, so
 * "every pair is measured" stays true as the palette changes.
 */
class ChapterColorsTest {

    private val variants: Map<String, ChapterColors> = buildMap {
        for (level in ContrastLevel.entries) {
            put("light/$level", chapterColors(darkTheme = false, contrast = level))
            put("dark/$level", chapterColors(darkTheme = true, contrast = level))
            put("trueBlack/$level", chapterColors(darkTheme = true, trueBlack = true, contrast = level))
        }
    }

    @Test
    fun everyPairPassesInEveryVariant() {
        val failures = variants.flatMap { (name, colors) -> ChapterContrast.failures(colors).map { "$name — $it" } }
        assertTrue("Contrast failures:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun pairsCoverEveryVariant() {
        assertEquals(9, variants.size)
        variants.values.forEach { assertTrue(ChapterContrast.pairs(it).size >= 30) }
    }

    @Test
    fun progressPlayedVsTrackAndTrackVsCard() {
        variants.forEach { (name, c) ->
            assertTrue("$name played/track", ChapterContrast.ratio(c.accent, c.progressTrack) >= 3f)
            assertTrue("$name track/card", ChapterContrast.ratio(c.progressTrack, c.card) >= 1.4f)
        }
    }

    @Test
    fun ratioMatchesKnownValues() {
        // White on black is 21:1; the spec's own measurement for accent on card is 4.99.
        assertEquals(21f, ChapterContrast.ratio(Color.White, Color.Black), 0.01f)
        assertEquals(4.99f, ChapterContrast.ratio(Color(0xFFB8501F), Color.White), 0.01f)
    }

    // Error roles are left out: the spec deliberately reuses Material's standard reds there.
    @Test
    fun noBaselinePurpleInMaterialScheme() {
        val baselines = listOf(lightColorScheme(), darkColorScheme())
        val baselineColours = baselines.flatMap {
            listOf(it.primary, it.secondary, it.tertiary, it.inversePrimary, it.outline, it.outlineVariant,
                it.secondaryContainer, it.primaryContainer, it.tertiaryContainer, it.surfaceTint, it.surfaceVariant,
                it.inverseSurface)
        }.toSet()
        variants.forEach { (name, c) ->
            val s = c.toMaterialColorScheme()
            val roles = mapOf(
                "primary" to s.primary, "secondary" to s.secondary, "secondaryContainer" to s.secondaryContainer,
                "tertiary" to s.tertiary, "tertiaryContainer" to s.tertiaryContainer, "inversePrimary" to s.inversePrimary,
                "outline" to s.outline, "outlineVariant" to s.outlineVariant, "surfaceVariant" to s.surfaceVariant,
                "inverseSurface" to s.inverseSurface,
            )
            roles.forEach { (role, colour) -> assertTrue("$name $role is a Material baseline colour", colour !in baselineColours) }
            assertEquals(Color.Transparent, s.surfaceTint)
            assertEquals("$name snackbar action", c.inverseAccent, s.inversePrimary)
            assertEquals(c.outline, s.outline)
            assertEquals(c.tertiary, s.tertiary)
        }
    }

    @Test
    fun accentTextSplitInLight() {
        val light = chapterColors(darkTheme = false)
        assertNotEquals(light.accent, light.accentText)
        assertTrue(ChapterContrast.ratio(light.accentText, light.background) >= 4.5f)
    }

    @Test
    fun trueBlackOnlyChangesSurfaces() {
        val dark = chapterColors(darkTheme = true)
        val black = chapterColors(darkTheme = true, trueBlack = true)
        assertEquals(Color.Black, black.background)
        assertEquals(dark.accent, black.accent)
        assertTrue(black.isTrueBlack)
        // True black is ignored in light theme.
        assertEquals(chapterColors(darkTheme = false), chapterColors(darkTheme = false, trueBlack = true))
    }

    @Test
    fun highContrastAddsCardBorder() {
        assertTrue(chapterColors(darkTheme = false, contrast = ContrastLevel.High).cardBorder)
        assertTrue(!chapterColors(darkTheme = false, contrast = ContrastLevel.Medium).cardBorder)
    }

    @Test
    fun systemContrastMapping() {
        assertEquals(ContrastLevel.Standard, contrastLevelOf(-1f))
        assertEquals(ContrastLevel.Standard, contrastLevelOf(0f))
        assertEquals(ContrastLevel.Medium, contrastLevelOf(0.5f))
        assertEquals(ContrastLevel.High, contrastLevelOf(1f))
    }
}

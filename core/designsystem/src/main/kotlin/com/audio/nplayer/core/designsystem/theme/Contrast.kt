package com.audio.nplayer.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * WCAG 2.x contrast checks over [ChapterColors] (redesign spec, Appendix 3 §11).
 * Used by the unit test over every palette variant and by a debug-build runtime check
 * for dynamic colour, whose pairings differ from Material's.
 */
object ChapterContrast {
    const val TEXT = 4.5f
    const val NON_TEXT = 3.0f
    /** A progress track must be visible against its surface. */
    const val VISIBLE = 1.4f

    data class ContrastPair(val name: String, val foreground: Color, val background: Color, val minimum: Float)

    data class Failure(val pair: ContrastPair, val ratio: Float) {
        override fun toString() = "${pair.name}: %.2f < %.2f".format(ratio, pair.minimum)
    }

    fun pairs(c: ChapterColors): List<ContrastPair> = buildList {
        fun text(name: String, fg: Color, bg: Color) = add(ContrastPair(name, fg, bg, TEXT))
        fun nonText(name: String, fg: Color, bg: Color) = add(ContrastPair(name, fg, bg, NON_TEXT))

        for ((surfaceName, surface) in listOf("background" to c.background, "card" to c.card, "sheet" to c.sheet)) {
            text("onSurface on $surfaceName", c.onSurface, surface)
            text("onSurfaceMuted on $surfaceName", c.onSurfaceMuted, surface)
            text("accentText on $surfaceName", c.accentText, surface)
            text("tertiary on $surfaceName", c.tertiary, surface)
            text("error on $surfaceName", c.error, surface)
        }
        text("onSurface on surfaceHighest", c.onSurface, c.surfaceHighest)
        text("onSurfaceMuted on surfaceHighest", c.onSurfaceMuted, c.surfaceHighest)
        text("accentText on accentContainer", c.accentText, c.accentContainer)
        text("onAccent on accent", c.onAccent, c.accent)
        text("onAccentContainer on accentContainer", c.onAccentContainer, c.accentContainer)
        text("onSecondaryContainer on secondaryContainer", c.onSecondaryContainer, c.secondaryContainer)
        text("onTertiary on tertiary", c.onTertiary, c.tertiary)
        text("onTertiaryContainer on tertiaryContainer", c.onTertiaryContainer, c.tertiaryContainer)
        text("onError on error", c.onError, c.error)
        text("onErrorContainer on errorContainer", c.onErrorContainer, c.errorContainer)
        text("inverseOnSurface on inverseSurface", c.inverseOnSurface, c.inverseSurface)
        text("inverseAccent on inverseSurface (snackbar action)", c.inverseAccent, c.inverseSurface)

        nonText("outline on card", c.outline, c.card)
        nonText("outline on background", c.outline, c.background)
        nonText("accent on card", c.accent, c.card)
        nonText("played accent on progressTrack", c.accent, c.progressTrack)
        add(ContrastPair("progressTrack on card", c.progressTrack, c.card, VISIBLE))
    }

    fun failures(colors: ChapterColors): List<Failure> = pairs(colors).mapNotNull { p ->
        val ratio = ratio(p.foreground, p.background)
        if (ratio + 0.005f < p.minimum) Failure(p, ratio) else null
    }

    /** Contrast ratio; a translucent foreground is composited over the background first. */
    fun ratio(foreground: Color, background: Color): Float {
        val fg = if (foreground.alpha < 1f) composite(foreground, background) else foreground
        val l1 = luminance(fg)
        val l2 = luminance(background)
        return ((max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)).toFloat()
    }

    private fun composite(fg: Color, bg: Color): Color {
        val a = fg.alpha
        return Color(
            red = fg.red * a + bg.red * (1 - a),
            green = fg.green * a + bg.green * (1 - a),
            blue = fg.blue * a + bg.blue * (1 - a),
        )
    }

    /** WCAG relative luminance of an sRGB colour. */
    fun luminance(color: Color): Double {
        fun channel(v: Float): Double {
            val c = v.toDouble()
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }
}

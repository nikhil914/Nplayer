package com.audio.nplayer.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * The Now Playing stage palette (redesign spec, Appendix 3 §3.7). The stage is dark in every app
 * theme. Its gradient is built from the cover's hue at absolute tones (24 → 12 → 4) with chroma
 * clamped, so white text keeps its contrast whatever the cover looks like.
 */
@Immutable
data class StageColors(
    /** Gradient stops: top, 45 % height, bottom. All [Color.Black] for the Black stage. */
    val top: Color,
    val mid: Color,
    val bottom: Color,
    /** Soft glow behind the cover on the Black stage (transparent otherwise). */
    val glow: Color,
    val content: Color = Color.White,
    val muted: Color = Color.White.copy(alpha = 0.76f),
    val faint: Color = Color.White.copy(alpha = 0.48f),
    val chip: Color = Color.White.copy(alpha = 0.14f),
    val chipBorder: Color = Color.White.copy(alpha = 0.10f),
    val chipActive: Color = Color.White.copy(alpha = 0.24f),
    val track: Color = Color.White.copy(alpha = 0.26f),
    val played: Color = Color.White,
    /** Play/pause glyph on the white disc: the cover hue at tone 28 (≥ 9:1 on white). */
    val playIcon: Color,
    /** Live values in the dock, sleep ring, bookmark ticks. */
    val accent: Color = Color(0xFFFF9466),
    val scrim: Color = Color.Black.copy(alpha = 0.20f),
    /** Undo / status pill on the stage is inverted so it stands out from the dark. */
    val pill: Color = Color.White,
    val onPill: Color = Color(0xFF1B1715),
    val pillAction: Color = Color(0xFF9E4217),
    val isBlack: Boolean = false,
)

object StageDefaults {
    const val TONE_TOP = 24.0
    const val TONE_MID = 12.0
    const val TONE_BOTTOM = 4.0
    const val TONE_PLAY_ICON = 28.0
    const val MAX_CHROMA = 36.0
    /** The blurred cover sits under the gradient at this alpha (Android 12+). */
    const val BLUR_ALPHA = 0.55f
}

/**
 * Stage colours for a cover whose dominant colour is [dominant].
 *
 * Tone and chroma are CIE L*a*b* lightness and chroma. HCT's tone is the same L*, and its chroma
 * is close enough for a clamp, so no colour library is needed.
 */
fun stageColors(dominant: Color, black: Boolean = false): StageColors {
    val playIcon = toneOf(dominant, StageDefaults.TONE_PLAY_ICON)
    return if (black) {
        StageColors(
            top = Color.Black, mid = Color.Black, bottom = Color.Black,
            glow = toneOf(dominant, 40.0).copy(alpha = 0.10f),
            playIcon = playIcon,
            isBlack = true,
        )
    } else {
        StageColors(
            top = toneOf(dominant, StageDefaults.TONE_TOP),
            mid = toneOf(dominant, StageDefaults.TONE_MID),
            bottom = toneOf(dominant, StageDefaults.TONE_BOTTOM),
            glow = Color.Transparent,
            playIcon = playIcon,
        )
    }
}

/** [color]'s hue at lightness [tone] (L*, 0–100) with chroma ≤ [maxChroma], kept inside sRGB. */
fun toneOf(color: Color, tone: Double, maxChroma: Double = StageDefaults.MAX_CHROMA): Color {
    val (_, a, b) = Lab.fromColor(color)
    val hue = atan2(b, a)
    var chroma = hypot(a, b).coerceAtMost(maxChroma)
    // Reduce chroma until the colour fits in sRGB (dark tones hold little chroma).
    repeat(40) {
        val rgb = Lab.toLinearRgb(tone, chroma * cos(hue), chroma * sin(hue))
        if (rgb.all { it in -0.0001..1.0001 } || chroma < 0.5) return Lab.toColor(rgb)
        chroma *= 0.9
    }
    return Lab.toColor(Lab.toLinearRgb(tone, 0.0, 0.0))
}

/** L* (0–100) of [color]: HCT tone. */
fun toneOf(color: Color): Double = Lab.fromColor(color).first

private object Lab {
    // D65 white point
    private const val XN = 0.95047
    private const val YN = 1.0
    private const val ZN = 1.08883
    private const val E = 216.0 / 24389.0
    private const val K = 24389.0 / 27.0

    fun fromColor(color: Color): Triple<Double, Double, Double> {
        val r = linearize(color.red.toDouble())
        val g = linearize(color.green.toDouble())
        val bl = linearize(color.blue.toDouble())
        val x = (0.4124564 * r + 0.3575761 * g + 0.1804375 * bl) / XN
        val y = (0.2126729 * r + 0.7151522 * g + 0.0721750 * bl) / YN
        val z = (0.0193339 * r + 0.1191920 * g + 0.9503041 * bl) / ZN
        val fx = f(x)
        val fy = f(y)
        val fz = f(z)
        return Triple(116.0 * fy - 16.0, 500.0 * (fx - fy), 200.0 * (fy - fz))
    }

    fun toLinearRgb(l: Double, a: Double, b: Double): DoubleArray {
        val fy = (l + 16.0) / 116.0
        val fx = fy + a / 500.0
        val fz = fy - b / 200.0
        val x = fInv(fx) * XN
        val y = (if (l > K * E) fy * fy * fy else l / K) * YN
        val z = fInv(fz) * ZN
        return doubleArrayOf(
            3.2404542 * x - 1.5371385 * y - 0.4985314 * z,
            -0.9692660 * x + 1.8760108 * y + 0.0415560 * z,
            0.0556434 * x - 0.2040259 * y + 1.0572252 * z,
        )
    }

    fun toColor(linear: DoubleArray): Color = Color(
        red = delinearize(linear[0]).toFloat(),
        green = delinearize(linear[1]).toFloat(),
        blue = delinearize(linear[2]).toFloat(),
    )

    private fun f(t: Double) = if (t > E) cbrt(t) else (K * t + 16.0) / 116.0
    private fun fInv(t: Double): Double { val t3 = t * t * t; return if (t3 > E) t3 else (116.0 * t - 16.0) / K }
    private fun linearize(c: Double) = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    private fun delinearize(c: Double): Double {
        val v = c.coerceIn(0.0, 1.0)
        return if (v <= 0.0031308) v * 12.92 else 1.055 * v.pow(1 / 2.4) - 0.055
    }
}

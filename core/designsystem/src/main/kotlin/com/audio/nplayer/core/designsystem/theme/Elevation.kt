package com.audio.nplayer.core.designsystem.theme

import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Shadow colour: warm near-black, never pure black (Appendix 3 §5.2). */
private val ShadowInk = Color(0xFF1B1715)

/**
 * Floating elevation (F1: mini player, selection action bar). Light: a soft drop shadow.
 * Dark: no shadow but a 1 dp white hairline inside the shape, which gives the element its
 * edge over dark lists. Apply before the background / clip of the element.
 */
@Composable
fun Modifier.floatingElevation(shape: Shape): Modifier {
    val colors = ChapterTheme.colors
    return if (colors.isDark) {
        border(1.dp, Color.White.copy(alpha = if (colors.isTrueBlack) 0.10f else 0.08f), shape)
    } else {
        shadow(
            elevation = 6.dp,
            shape = shape,
            clip = false,
            ambientColor = ShadowInk.copy(alpha = 0.08f),
            spotColor = ShadowInk.copy(alpha = 0.14f),
        )
    }
}

/** Dialog elevation (F2): a deeper shadow in light, a hairline in dark. */
@Composable
fun Modifier.dialogElevation(shape: Shape): Modifier {
    val colors = ChapterTheme.colors
    return if (colors.isDark) {
        border(1.dp, Color.White.copy(alpha = if (colors.isTrueBlack) 0.10f else 0.08f), shape)
    } else {
        shadow(
            elevation = 12.dp,
            shape = shape,
            clip = false,
            ambientColor = ShadowInk.copy(alpha = 0.10f),
            spotColor = ShadowInk.copy(alpha = 0.18f),
        )
    }
}

/** High-contrast card border (§3.3); no-op otherwise. */
@Composable
fun Modifier.cardContrastBorder(shape: Shape): Modifier {
    val colors = ChapterTheme.colors
    return if (colors.cardBorder) border(1.dp, colors.outline, shape) else this
}

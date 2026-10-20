package com.audio.nplayer.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Corner tokens. */
@Immutable
data class ChapterShapes(
    /** One UI "card group" container. */
    val cardGroup: Shape = RoundedCornerShape(26.dp),
    /** Cover art in grids, book detail, Now Playing. */
    val artwork: Shape = RoundedCornerShape(16.dp),
    /** Small cover thumbnails in list rows / mini player. */
    val artworkSmall: Shape = RoundedCornerShape(10.dp),
    /** Bottom sheets (top corners only). */
    val sheet: Shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
    /** Tabs, chips, buttons. */
    val pill: Shape = CircleShape,
    /** Dialogs and menus. */
    val dialog: Shape = RoundedCornerShape(26.dp),
)

internal fun ChapterShapes.toMaterialShapes() = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

/** Spacing scale + layout constants. */
@Immutable
data class ChapterSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    /** Horizontal screen gutter. */
    val gutter: Dp = 16.dp,
    /** Padding inside a card group row. */
    val rowHorizontal: Dp = 20.dp,
    val rowMinHeight: Dp = 64.dp,
    val touchTarget: Dp = 48.dp,
    val pillHeight: Dp = 36.dp,
    val miniPlayerHeight: Dp = 64.dp,
    /** Fraction of the window height used by an expanded large title. */
    val largeTitleFraction: Float = 0.40f,
)

/** Motion tokens (ms + easing). */
object ChapterMotion {
    const val SHORT = 150
    const val MEDIUM = 300
    const val LONG = 450

    val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}

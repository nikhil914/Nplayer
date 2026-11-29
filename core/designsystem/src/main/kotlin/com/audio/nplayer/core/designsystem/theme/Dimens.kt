package com.audio.nplayer.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * Corner scale (redesign spec, Appendix 3 §6.1). Nested radius rule: inner = outer − inset.
 */
object ChapterRadius {
    val xs: Dp = 6.dp
    val sm: Dp = 10.dp
    val md: Dp = 14.dp
    val lg: Dp = 20.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 28.dp
}

/** Corner tokens. */
@Immutable
data class ChapterShapes(
    /** One UI "card group" container. */
    val cardGroup: Shape = RoundedCornerShape(ChapterRadius.xl),
    /** Large cover art: Now Playing, Book detail. Continuous corners. */
    val artworkHero: Shape = ContinuousCornerShape(ChapterRadius.xxl),
    /** Cover art in grids (≥ 100 dp). */
    val artwork: Shape = RoundedCornerShape(ChapterRadius.lg),
    /** Covers in 56–64 dp list rows. */
    val artworkRow: Shape = RoundedCornerShape(12.dp),
    /** Small cover thumbnails (mini player, 44–48 dp). */
    val artworkSmall: Shape = RoundedCornerShape(ChapterRadius.sm),
    /** Bottom sheets (top corners only). */
    val sheet: Shape = RoundedCornerShape(topStart = ChapterRadius.xl, topEnd = ChapterRadius.xl),
    /** Tabs, chips, buttons, progress caps. */
    val pill: Shape = CircleShape,
    /** Dialogs. */
    val dialog: Shape = RoundedCornerShape(ChapterRadius.xxl),
    /** Dropdown and overflow menus. */
    val menu: Shape = RoundedCornerShape(ChapterRadius.md),
    /** Floating mini player card. Continuous corners. */
    val miniPlayer: Shape = ContinuousCornerShape(22.dp),
    /** Snackbars, text fields, tooltips. */
    val small: Shape = RoundedCornerShape(ChapterRadius.sm),
    /** Badges, progress ends inside covers. */
    val extraSmall: Shape = RoundedCornerShape(ChapterRadius.xs),
)

internal fun ChapterShapes.toMaterialShapes() = Shapes(
    extraSmall = RoundedCornerShape(ChapterRadius.xs),
    small = RoundedCornerShape(ChapterRadius.sm),
    medium = RoundedCornerShape(ChapterRadius.md),
    large = RoundedCornerShape(ChapterRadius.lg),
    extraLarge = RoundedCornerShape(ChapterRadius.xxl),
)

/**
 * Rounded rectangle with continuous ("squircle") corners: each corner starts [smoothing] × radius
 * further along the edge and blends in with a single cubic, so the curvature has no hard step where
 * the straight edge meets the arc. Used only where the radius is large and the edge prominent
 * (hero artwork, mini player); everywhere else circular arcs are indistinguishable and cheaper.
 */
@Immutable
class ContinuousCornerShape(
    private val radius: Dp,
    private val smoothing: Float = 0.6f,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val r = with(density) { radius.toPx() }
        // Extent of the corner along each edge, clamped so opposite corners never overlap.
        val p = min(r * (1f + smoothing), min(w, h) / 2f)
        if (p <= 0f) return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
        // Control-point distance from the curve's ends. 0.5523 approximates a circular arc;
        // larger values pull the curve toward the corner, which together with the longer extent
        // gives the softer continuous shoulder.
        val k = p * (CIRCLE_KAPPA + 0.2f * smoothing)
        val path = Path().apply {
            moveTo(p, 0f)
            lineTo(w - p, 0f)
            cubicTo(w - p + k, 0f, w, p - k, w, p)
            lineTo(w, h - p)
            cubicTo(w, h - p + k, w - p + k, h, w - p, h)
            lineTo(p, h)
            cubicTo(p - k, h, 0f, h - p + k, 0f, h - p)
            lineTo(0f, p)
            cubicTo(0f, p - k, p - k, 0f, p, 0f)
            close()
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        other is ContinuousCornerShape && other.radius == radius && other.smoothing == smoothing

    override fun hashCode(): Int = 31 * radius.hashCode() + smoothing.hashCode()

    override fun toString(): String = "ContinuousCornerShape(radius=$radius, smoothing=$smoothing)"

    private companion object {
        const val CIRCLE_KAPPA = 0.5523f
    }
}

/** Spacing scale + layout constants (Appendix 3 §7). Base grid 4 dp. */
@Immutable
data class ChapterSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    /** Row horizontal padding, section header top. */
    val xl: Dp = 20.dp,
    /** Between card groups, sheet padding. */
    val xxl: Dp = 24.dp,
    /** Between major regions. */
    val xxxl: Dp = 32.dp,
    /** Above an empty state, bottom of sheets. */
    val huge: Dp = 48.dp,
    /** Onboarding hero spacing. */
    val giant: Dp = 64.dp,
    /** Horizontal screen gutter (phones). */
    val gutter: Dp = 16.dp,
    /** Lists and settings centre with this cap on tablets and landscape. */
    val contentMaxWidth: Dp = 640.dp,
    /** Padding inside a card group row. */
    val rowHorizontal: Dp = 20.dp,
    val rowVertical: Dp = 14.dp,
    val rowMinHeight: Dp = 64.dp,
    val touchTarget: Dp = 48.dp,
    /** Now Playing transport and sheet presets. */
    val touchTargetComfort: Dp = 56.dp,
    /** Car mode minimum. */
    val touchTargetCar: Dp = 96.dp,
    /** Chips and tabs. The redesign moves this to 40 dp with the navigation phase. */
    val pillHeight: Dp = 36.dp,
    /** Primary actions (Play on Book detail, sheet primaries). */
    val pillHeightLarge: Dp = 52.dp,
    val miniPlayerHeight: Dp = 64.dp,
    /** Mini player inset from the screen sides and the bar below it. */
    val miniPlayerInset: Dp = 8.dp,
    /** Fraction of the window height used by an expanded large title on pushed screens (A4 #1). */
    val largeTitleFraction: Float = 0.36f,
    /** Tab roots (Home, Library, Search, You) use a shorter title: the bottom chrome already takes room. */
    val largeTitleFractionRoot: Float = 0.32f,
    /** Bottom navigation bar content height (above the system inset). */
    val bottomBarHeight: Dp = 64.dp,
    /** Navigation rail width on wide or short windows. */
    val railWidth: Dp = 80.dp,
)

/**
 * Motion tokens (Appendix 3 §10.1).
 *
 * Springs are for anything positional or gesture-driven; tweens ([SHORT]…[XLONG] with the
 * emphasized easings) only for things that appear or disappear. Check [LocalReducedMotion]
 * (via [ChapterTheme.reducedMotion]) before running anything decorative or infinite.
 */
object ChapterMotion {
    const val SHORT = 150
    const val MEDIUM = 300
    const val LONG = 450
    /** Stage gradient crossfade only. */
    const val XLONG = 600

    val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** Seek-bar grow, chip press squish, switch thumb. */
    fun <T> spatialFast(): SpringSpec<T> = spring(dampingRatio = 0.9f, stiffness = 1400f)
    /** Sheet open/close, mini player settle, tab indicator slide, card expand. */
    fun <T> spatialDefault(): SpringSpec<T> = spring(dampingRatio = 0.9f, stiffness = 700f)
    /** Now Playing open/close (shared cover flight). */
    fun <T> spatialSlow(): SpringSpec<T> = spring(dampingRatio = 0.9f, stiffness = 300f)
    /** Only for the play/pause shape morph and the bookmark-added pop. */
    fun <T> spatialExpressive(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = 800f)
    /** Colour changes on press. */
    fun <T> effectsFast(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 3800f)
    /** Selected-state colour, fill toggles. */
    fun <T> effectsDefault(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 1600f)
    /** Stage gradient change on book switch. */
    fun <T> effectsSlow(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 800f)
}

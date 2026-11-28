package com.audio.nplayer.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.audio.nplayer.core.designsystem.R

/** Weights declared per family. One variable file, so extra weights cost nothing on disk. */
private val InterWeights = listOf(400, 450, 500, 550, 600, 650, 700)

private fun interFont(weight: Int, opticalSize: Float) = Font(
    resId = R.font.inter_variable,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.Setting("opsz", opticalSize),
    ),
)

private fun interFamily(opticalSize: Float) = FontFamily(InterWeights.map { interFont(it, opticalSize) })

/** Inter 4 (OFL, bundled), text optical size (opsz 14) — everything below 20 sp. */
val InterText: FontFamily = interFamily(14f)

/** Inter Display optical size (opsz 32) — styles at 22 sp and up. */
val InterDisplay: FontFamily = interFamily(32f)

/** Intermediate optical size (opsz 24) for the 20 sp top bar title. */
val InterTitle: FontFamily = interFamily(24f)

/** Kept for existing callers: the text optical size. */
val Inter: FontFamily = InterText

private const val TABULAR = "tnum"
private const val TIME_FEATURES = "tnum, ss01"
private const val CAPS_FEATURES = "case"

/** Centres text optically inside pills and chips at every font scale. */
private val CenteredLineHeight = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

/** Chapter type scale (redesign spec, Appendix 3 §4.2). Feature code reads these via [ChapterTheme.typography]. */
@Immutable
data class ChapterTypography(
    /** Speed readout "1.25×", sleep countdown, car-mode chapter time. */
    val displayNumeric: TextStyle,
    /** Expanded large screen title ("Library"). */
    val largeTitle: TextStyle,
    /** Book detail title on tablets, onboarding hero, stats hero number. */
    val headline: TextStyle,
    /** Now Playing book title. */
    val displayTitle: TextStyle,
    /** Collapsed top bar title. */
    val topBarTitle: TextStyle,
    /** Sheet and dialog titles, hero row titles. */
    val titleSmall: TextStyle,
    val listTitle: TextStyle,
    val listSubtitle: TextStyle,
    val body: TextStyle,
    /** Transcript lines, expanded book description. */
    val bodyReading: TextStyle,
    /** Card group headers (sentence case). */
    val sectionHeader: TextStyle,
    /** ALL-CAPS micro labels on the Now Playing stage only. */
    val eyebrow: TextStyle,
    /** Buttons, tabs, chips. */
    val label: TextStyle,
    /** Primary 52 dp pill label, car-mode button labels. */
    val labelLarge: TextStyle,
    val caption: TextStyle,
    /** Elapsed / remaining time, durations — tabular figures so digits don't jitter. */
    val time: TextStyle,
    /** Now Playing elapsed / remaining under the seek bar. */
    val timeLarge: TextStyle,
    /** "1.5×" badge on covers, "NEW", counts. */
    val badge: TextStyle,
)

private fun style(
    family: FontFamily,
    weight: Int,
    size: TextUnit,
    lineHeight: TextUnit,
    tracking: Float = 0f,
    features: String? = null,
) = TextStyle(
    fontFamily = family,
    fontWeight = FontWeight(weight),
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = tracking.em,
    fontFeatureSettings = features,
    lineHeightStyle = CenteredLineHeight,
)

/**
 * Builds the type scale. In dark themes, body-weight styles go from 400 to 450:
 * light text on dark backgrounds reads thinner.
 */
fun chapterTypography(isDark: Boolean): ChapterTypography {
    val bodyWeight = if (isDark) 450 else 400
    return ChapterTypography(
        displayNumeric = style(InterDisplay, 600, 56.sp, 60.sp, -0.03f, TIME_FEATURES),
        largeTitle = style(InterDisplay, 700, 34.sp, 40.sp, -0.025f),
        headline = style(InterDisplay, 650, 28.sp, 34.sp, -0.02f),
        displayTitle = style(InterDisplay, 600, 24.sp, 30.sp, -0.015f),
        topBarTitle = style(InterTitle, 600, 20.sp, 26.sp, -0.01f),
        titleSmall = style(InterText, 600, 17.sp, 22.sp, -0.005f),
        listTitle = style(InterText, 550, 17.sp, 22.sp, -0.005f),
        listSubtitle = style(InterText, bodyWeight, 14.sp, 19.sp),
        body = style(InterText, bodyWeight, 15.sp, 22.sp),
        bodyReading = style(InterText, bodyWeight, 18.sp, 28.sp, 0.005f),
        sectionHeader = style(InterText, 600, 13.sp, 18.sp, 0.01f),
        eyebrow = style(InterText, 600, 12.sp, 16.sp, 0.06f, CAPS_FEATURES),
        label = style(InterText, 550, 14.sp, 18.sp, 0.005f),
        labelLarge = style(InterText, 600, 16.sp, 20.sp),
        caption = style(InterText, bodyWeight, 12.sp, 16.sp, 0.01f),
        time = style(InterText, 500, 13.sp, 16.sp, 0.01f, TIME_FEATURES),
        timeLarge = style(InterText, 550, 15.sp, 20.sp, 0f, TIME_FEATURES),
        badge = style(InterText, 600, 11.sp, 14.sp, 0.02f, TABULAR),
    )
}

internal val DefaultChapterTypography = chapterTypography(isDark = false)

/**
 * Material 3 typography mapped onto the Chapter scale (§4.3), so stock M3 components
 * (LargeTopAppBar, dialogs, chips, text fields) pick up the One UI–style sizes.
 */
internal fun ChapterTypography.toMaterialTypography(): Typography = Typography(
    displayLarge = displayNumeric,
    displayMedium = displayNumeric.copy(fontSize = 45.sp, lineHeight = 52.sp),
    displaySmall = headline.copy(fontSize = 36.sp, lineHeight = 44.sp),
    // LargeTopAppBar expanded title
    headlineLarge = largeTitle,
    headlineMedium = headline,
    headlineSmall = displayTitle,
    // Collapsed top bar title
    titleLarge = topBarTitle,
    // M3 dialog and sheet titles
    titleMedium = titleSmall,
    titleSmall = label,
    bodyLarge = body.copy(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = listSubtitle,
    bodySmall = caption,
    labelLarge = label,
    labelMedium = caption.copy(fontWeight = FontWeight(550)),
    labelSmall = badge,
)

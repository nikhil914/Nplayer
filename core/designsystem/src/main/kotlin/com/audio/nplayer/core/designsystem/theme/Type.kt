package com.audio.nplayer.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.audio.nplayer.core.designsystem.R

private fun interFont(weight: FontWeight) = Font(
    resId = R.font.inter_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

/** Inter (OFL, bundled) — one variable font file serves every weight. */
val Inter: FontFamily = FontFamily(
    interFont(FontWeight.Normal),
    interFont(FontWeight.Medium),
    interFont(FontWeight.SemiBold),
    interFont(FontWeight.Bold),
)

private const val TABULAR_FIGURES = "tnum"

/** Chapter type scale. Feature code reads these via [ChapterTheme.typography]. */
@Immutable
data class ChapterTypography(
    /** Expanded large screen title ("Library"). */
    val largeTitle: TextStyle,
    /** Collapsed top bar title. */
    val topBarTitle: TextStyle,
    /** Now Playing book title. */
    val displayTitle: TextStyle,
    val listTitle: TextStyle,
    val listSubtitle: TextStyle,
    val sectionHeader: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    /** Elapsed / remaining time, speed — tabular figures so digits don't jitter. */
    val time: TextStyle,
)

internal val DefaultChapterTypography = ChapterTypography(
    largeTitle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.02).em),
    topBarTitle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    displayTitle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    listTitle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 22.sp),
    listSubtitle = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 19.sp),
    sectionHeader = TextStyle(fontFamily = Inter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.01.em),
    body = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    label = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp),
    caption = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    time = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 16.sp, fontFeatureSettings = TABULAR_FIGURES),
)

/**
 * Material 3 typography mapped onto the Chapter scale, so stock M3 components
 * (LargeTopAppBar, dialogs, chips) pick up the One UI–style sizes.
 */
internal fun ChapterTypography.toMaterialTypography(): Typography {
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = Inter),
        displayMedium = base.displayMedium.copy(fontFamily = Inter),
        displaySmall = base.displaySmall.copy(fontFamily = Inter),
        // LargeTopAppBar expanded title
        headlineLarge = largeTitle,
        headlineMedium = largeTitle,
        headlineSmall = displayTitle,
        // Collapsed top bar title
        titleLarge = topBarTitle,
        titleMedium = listTitle,
        titleSmall = label,
        bodyLarge = body.copy(fontSize = 16.sp),
        bodyMedium = listSubtitle,
        bodySmall = caption,
        labelLarge = label,
        labelMedium = caption.copy(fontWeight = FontWeight.Medium),
        labelSmall = caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
    )
}

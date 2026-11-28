package com.audio.nplayer.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Raw palette. Never reference these from features — use [ChapterTheme.colors].
 *
 * Neutrals are warm (hue ≈ 25°, chroma 1–2 %) so they sit calmly next to the terracotta accent.
 * Values follow the redesign spec, Appendix 3 §3.2–3.3.
 */
internal object Palette {
    // Accent: terracotta — original to Chapter.
    val AccentLight = Color(0xFFB8501F)
    val AccentTextLight = Color(0xFF9E4217)
    val AccentLightContainer = Color(0xFFFFDCCB)
    val OnAccentLightContainer = Color(0xFF3B1404)
    val AccentDark = Color(0xFFFF9466)
    val AccentDarkContainer = Color(0xFF5A2410)
    val OnAccentDarkContainer = Color(0xFFFFDBCB)

    // Neutrals — light
    val LightBackground = Color(0xFFF4F3F2)
    val LightCard = Color(0xFFFFFFFF)
    val LightSheet = Color(0xFFFCFBFA)
    val LightSurfaceHighest = Color(0xFFECE9E7)
    val LightOnSurface = Color(0xFF1B1715)
    val LightMuted = Color(0xFF67615D)
    val LightOutline = Color(0xFF8C8580)
    val LightDivider = Color(0xFFE7E3E0)
    val LightTrack = Color(0xFFD8D2CE)
    val LightBuffered = Color(0xFFC4BCB7)

    // Neutrals — dark
    val DarkBackground = Color(0xFF0F0E0D)
    val DarkCard = Color(0xFF1C1A19)
    val DarkSheet = Color(0xFF252220)
    val DarkSurfaceHighest = Color(0xFF302C2A)
    val DarkSurfaceHigh = Color(0xFF2B2826)
    val DarkOnSurface = Color(0xFFF3EFEC)
    val DarkMuted = Color(0xFFA8A19C)
    val DarkOutline = Color(0xFF7A736E)
    val DarkDivider = Color(0xFF2F2B29)
    val DarkTrack = Color(0xFF45403C)
    val DarkBuffered = Color(0xFF5A544F)

    // True black (AMOLED)
    val BlackBackground = Color(0xFF000000)
    val BlackCard = Color(0xFF121110)
    val BlackSheet = Color(0xFF1A1817)
    val BlackSurfaceHighest = Color(0xFF242120)
    val BlackDivider = Color(0xFF221F1D)
    val BlackTrack = Color(0xFF3A3633)
    val BlackBuffered = Color(0xFF4E4844)
    val BlackAccentContainer = Color(0xFF4A1D0C)
    val BlackSecondaryContainer = Color(0xFF2E241F)

    // Secondary: quiet warm tonal fill
    val SecondaryContainerLight = Color(0xFFF3E7E0)
    val OnSecondaryContainerLight = Color(0xFF3A2A22)
    val SecondaryContainerDark = Color(0xFF3B2E27)
    val OnSecondaryContainerDark = Color(0xFFF3DED3)

    // Tertiary: teal, *state* only (finished, on server, downloaded)
    val TertiaryLight = Color(0xFF2D6A64)
    val TertiaryContainerLight = Color(0xFFCDEDE7)
    val OnTertiaryContainerLight = Color(0xFF0A2A26)
    val TertiaryDark = Color(0xFF8ED3C9)
    val TertiaryContainerDark = Color(0xFF134D47)
    val OnTertiaryContainerDark = Color(0xFFCDEDE7)

    val Error = Color(0xFFC62B20)
    val ErrorContainer = Color(0xFFFFDAD5)
    val OnErrorContainer = Color(0xFF410002)
    val ErrorDark = Color(0xFFFF8A80)
    val ErrorContainerDark = Color(0xFF8C1D18)
    val OnErrorContainerDark = Color(0xFFFFDAD5)

    val InverseSurfaceLight = Color(0xFF2B2725)
    val InverseOnSurfaceLight = Color(0xFFF4F0EE)
    val InverseAccentLight = Color(0xFFFFB596)
    val InverseSurfaceDark = Color(0xFFE9E4E1)
    val InverseOnSurfaceDark = Color(0xFF1C1A19)
    val InverseAccentDark = Color(0xFF9E4217)
}

/** System contrast setting (Android 14+), mapped to three palette variants. */
enum class ContrastLevel { Standard, Medium, High }

/**
 * Semantic colour tokens. One accent, warm neutral surfaces.
 * - [background]: screen background behind card groups (L0).
 * - [card]: rounded "card group" containers, list rows (L1).
 * - [sheet]: bottom sheets, menus, mini player (L2 / floating).
 * - [surfaceHighest]: chips, fields and tracks that sit on L1/L2 (L2+).
 *
 * Rules (see `core/designsystem/README.md`): accent *text* uses [accentText]; at most one
 * [accent]-filled element per screen; [tertiary] means state, never action.
 */
@Immutable
data class ChapterColors(
    val accent: Color,
    val onAccent: Color,
    /** Accent-coloured text and icons on any surface (passes 4.5:1 where [accent] may not). */
    val accentText: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val background: Color,
    val card: Color,
    val sheet: Color,
    val surfaceHighest: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    /** 3:1 boundary: chip/field borders, checkbox off. */
    val outline: Color,
    /** Decorative hairline, below 3:1 by design. */
    val divider: Color,
    val progressTrack: Color,
    val progressBuffered: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
    /** Snackbar action colour. */
    val inverseAccent: Color,
    /** Alpha of the black scrim behind sheets and dialogs. */
    val scrimAlpha: Float,
    val isDark: Boolean,
    /** True black (AMOLED) surfaces. */
    val isTrueBlack: Boolean = false,
    /** Card groups get a 1 dp [outline] border (high contrast). */
    val cardBorder: Boolean = false,
) {
    val scrim: Color get() = Color.Black.copy(alpha = scrimAlpha)
}

internal val LightChapterColors = ChapterColors(
    accent = Palette.AccentLight,
    onAccent = Color.White,
    accentText = Palette.AccentTextLight,
    accentContainer = Palette.AccentLightContainer,
    onAccentContainer = Palette.OnAccentLightContainer,
    secondaryContainer = Palette.SecondaryContainerLight,
    onSecondaryContainer = Palette.OnSecondaryContainerLight,
    tertiary = Palette.TertiaryLight,
    onTertiary = Color.White,
    tertiaryContainer = Palette.TertiaryContainerLight,
    onTertiaryContainer = Palette.OnTertiaryContainerLight,
    background = Palette.LightBackground,
    card = Palette.LightCard,
    sheet = Palette.LightSheet,
    surfaceHighest = Palette.LightSurfaceHighest,
    onSurface = Palette.LightOnSurface,
    onSurfaceMuted = Palette.LightMuted,
    outline = Palette.LightOutline,
    divider = Palette.LightDivider,
    progressTrack = Palette.LightTrack,
    progressBuffered = Palette.LightBuffered,
    error = Palette.Error,
    onError = Color.White,
    errorContainer = Palette.ErrorContainer,
    onErrorContainer = Palette.OnErrorContainer,
    inverseSurface = Palette.InverseSurfaceLight,
    inverseOnSurface = Palette.InverseOnSurfaceLight,
    inverseAccent = Palette.InverseAccentLight,
    scrimAlpha = 0.32f,
    isDark = false,
)

internal val DarkChapterColors = ChapterColors(
    accent = Palette.AccentDark,
    onAccent = Color(0xFF2A0E02),
    accentText = Palette.AccentDark,
    accentContainer = Palette.AccentDarkContainer,
    onAccentContainer = Palette.OnAccentDarkContainer,
    secondaryContainer = Palette.SecondaryContainerDark,
    onSecondaryContainer = Palette.OnSecondaryContainerDark,
    tertiary = Palette.TertiaryDark,
    onTertiary = Color(0xFF003731),
    tertiaryContainer = Palette.TertiaryContainerDark,
    onTertiaryContainer = Palette.OnTertiaryContainerDark,
    background = Palette.DarkBackground,
    card = Palette.DarkCard,
    sheet = Palette.DarkSheet,
    surfaceHighest = Palette.DarkSurfaceHighest,
    onSurface = Palette.DarkOnSurface,
    onSurfaceMuted = Palette.DarkMuted,
    outline = Palette.DarkOutline,
    divider = Palette.DarkDivider,
    progressTrack = Palette.DarkTrack,
    progressBuffered = Palette.DarkBuffered,
    error = Palette.ErrorDark,
    onError = Color(0xFF690005),
    errorContainer = Palette.ErrorContainerDark,
    onErrorContainer = Palette.OnErrorContainerDark,
    inverseSurface = Palette.InverseSurfaceDark,
    inverseOnSurface = Palette.InverseOnSurfaceDark,
    inverseAccent = Palette.InverseAccentDark,
    scrimAlpha = 0.60f,
    isDark = true,
)

/** Medium / high contrast overrides (§3.3). Only the roles that change. */
internal fun ChapterColors.withContrast(level: ContrastLevel): ChapterColors = when (level) {
    ContrastLevel.Standard -> this
    ContrastLevel.Medium -> if (isDark) {
        copy(
            accent = Color(0xFFFFA27A), accentText = Color(0xFFFFA27A), onSurfaceMuted = Color(0xFFBDB6B1),
            outline = Color(0xFF948C87), divider = Color(0xFF3E3936), progressTrack = Color(0xFF5A544F),
        )
    } else {
        copy(
            accent = Color(0xFF9E4217), accentText = Color(0xFF863813), onSurfaceMuted = Color(0xFF56504C),
            outline = Color(0xFF6F6964), divider = Color(0xFFD6D0CC), progressTrack = Color(0xFFC4BCB7),
        )
    }
    ContrastLevel.High -> if (isDark) {
        copy(
            accent = Color(0xFFFFC2A6), accentText = Color(0xFFFFC2A6), onSurfaceMuted = Color(0xFFDAD4CF),
            outline = Color(0xFFB8B0AB), divider = Color(0xFF7A736E), progressTrack = Color(0xFF7A736E),
            cardBorder = true,
        )
    } else {
        // Spec §3.3 lists #8C8580 for the track, but the high-contrast accent #7A3110 only
        // reaches 2.5:1 against it. #ADA59F keeps played vs track ≥ 3:1 and track vs card 2.4:1.
        copy(
            accent = Color(0xFF7A3110), accentText = Color(0xFF6A2A0C), onSurfaceMuted = Color(0xFF3D3835),
            outline = Color(0xFF4F4A46), divider = Color(0xFF8C8580), progressTrack = Color(0xFFADA59F),
            cardBorder = true,
        )
    }
}

/** True black overrides for the static palette (dark only). */
internal fun ChapterColors.withTrueBlack(): ChapterColors = copy(
    accentContainer = Palette.BlackAccentContainer,
    secondaryContainer = Palette.BlackSecondaryContainer,
    background = Palette.BlackBackground,
    card = Palette.BlackCard,
    sheet = Palette.BlackSheet,
    surfaceHighest = Palette.BlackSurfaceHighest,
    divider = if (cardBorder) divider else Palette.BlackDivider,
    progressTrack = if (progressTrack == Palette.DarkTrack) Palette.BlackTrack else progressTrack,
    progressBuffered = Palette.BlackBuffered,
    scrimAlpha = 0.72f,
    isTrueBlack = true,
)

/** Static Chapter palette for a theme / contrast combination. */
fun chapterColors(
    darkTheme: Boolean,
    trueBlack: Boolean = false,
    contrast: ContrastLevel = ContrastLevel.Standard,
): ChapterColors {
    val base = (if (darkTheme) DarkChapterColors else LightChapterColors).withContrast(contrast)
    return if (darkTheme && trueBlack) base.withTrueBlack() else base
}

/**
 * Derives Chapter tokens from a Material You dynamic scheme (Android 12+), per §3.4.
 * True black keeps the wallpaper tint on cards and sheets; only the background goes black.
 */
internal fun ColorScheme.toChapterColors(isDark: Boolean, trueBlack: Boolean = false): ChapterColors {
    val black = isDark && trueBlack
    return ChapterColors(
        accent = primary,
        onAccent = onPrimary,
        accentText = primary,
        accentContainer = primaryContainer,
        onAccentContainer = onPrimaryContainer,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = when {
            black -> Color.Black
            isDark -> surface
            else -> surfaceContainer
        },
        card = if (isDark && !black) surfaceContainer else surfaceContainerLowest,
        sheet = if (isDark && !black) surfaceContainerHigh else surfaceContainerLow,
        surfaceHighest = if (black) surfaceContainerHigh else surfaceContainerHighest,
        onSurface = onSurface,
        onSurfaceMuted = onSurfaceVariant,
        outline = outline,
        divider = outlineVariant,
        progressTrack = outlineVariant,
        progressBuffered = outline.copy(alpha = 0.6f),
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        inverseAccent = inversePrimary,
        scrimAlpha = when {
            black -> 0.72f
            isDark -> 0.60f
            else -> 0.32f
        },
        isDark = isDark,
        isTrueBlack = black,
    )
}

package com.audio.nplayer.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Raw palette. Never reference these from features — use [ChapterTheme.colors]. */
internal object Palette {
    // Accent: terracotta — original to Chapter.
    val AccentLight = Color(0xFFB8501F)
    val AccentLightContainer = Color(0xFFFFE3D6)
    val OnAccentLightContainer = Color(0xFF3B1404)
    val AccentDark = Color(0xFFFF9466)
    val AccentDarkContainer = Color(0xFF5A2410)
    val OnAccentDarkContainer = Color(0xFFFFDBCB)

    // Neutrals — light
    val LightBackground = Color(0xFFF4F4F6)
    val LightCard = Color(0xFFFFFFFF)
    val LightSheet = Color(0xFFFBFBFC)
    val LightOnSurface = Color(0xFF121214)
    val LightMuted = Color(0xFF6C6C74)
    val LightDivider = Color(0xFFE6E6EA)
    val LightTrack = Color(0xFFDCDCE1)

    // Neutrals — dark
    val DarkBackground = Color(0xFF0F0F11)
    val DarkCard = Color(0xFF1C1C1F)
    val DarkSheet = Color(0xFF232327)
    val DarkOnSurface = Color(0xFFF2F2F4)
    val DarkMuted = Color(0xFF9C9CA4)
    val DarkDivider = Color(0xFF2C2C31)
    val DarkTrack = Color(0xFF3A3A40)

    // True black (AMOLED)
    val BlackBackground = Color(0xFF000000)
    val BlackCard = Color(0xFF141416)
    val BlackSheet = Color(0xFF18181B)
    val BlackDivider = Color(0xFF242428)

    val Error = Color(0xFFD93025)
    val ErrorDark = Color(0xFFFF8A80)
}

/**
 * Semantic colour tokens. One accent, neutral surfaces.
 * - [background]: screen background behind card groups.
 * - [card]: rounded "card group" containers, list rows.
 * - [sheet]: bottom sheets, menus, mini player.
 */
@Immutable
data class ChapterColors(
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val background: Color,
    val card: Color,
    val sheet: Color,
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val divider: Color,
    val progressTrack: Color,
    val error: Color,
    val isDark: Boolean,
)

internal val LightChapterColors = ChapterColors(
    accent = Palette.AccentLight,
    onAccent = Color.White,
    accentContainer = Palette.AccentLightContainer,
    onAccentContainer = Palette.OnAccentLightContainer,
    background = Palette.LightBackground,
    card = Palette.LightCard,
    sheet = Palette.LightSheet,
    onSurface = Palette.LightOnSurface,
    onSurfaceMuted = Palette.LightMuted,
    divider = Palette.LightDivider,
    progressTrack = Palette.LightTrack,
    error = Palette.Error,
    isDark = false,
)

internal val DarkChapterColors = ChapterColors(
    accent = Palette.AccentDark,
    onAccent = Color(0xFF2A0E02),
    accentContainer = Palette.AccentDarkContainer,
    onAccentContainer = Palette.OnAccentDarkContainer,
    background = Palette.DarkBackground,
    card = Palette.DarkCard,
    sheet = Palette.DarkSheet,
    onSurface = Palette.DarkOnSurface,
    onSurfaceMuted = Palette.DarkMuted,
    divider = Palette.DarkDivider,
    progressTrack = Palette.DarkTrack,
    error = Palette.ErrorDark,
    isDark = true,
)

internal fun ChapterColors.withTrueBlack(): ChapterColors = copy(
    background = Palette.BlackBackground,
    card = Palette.BlackCard,
    sheet = Palette.BlackSheet,
    divider = Palette.BlackDivider,
)

/** Derives Chapter tokens from a Material You dynamic scheme (Android 12+). */
internal fun ColorScheme.toChapterColors(isDark: Boolean): ChapterColors = ChapterColors(
    accent = primary,
    onAccent = onPrimary,
    accentContainer = primaryContainer,
    onAccentContainer = onPrimaryContainer,
    background = if (isDark) surface else surfaceContainerLow,
    card = if (isDark) surfaceContainer else surfaceContainerLowest,
    sheet = surfaceContainerHigh,
    onSurface = onSurface,
    onSurfaceMuted = onSurfaceVariant,
    divider = outlineVariant,
    progressTrack = surfaceVariant,
    error = error,
    isDark = isDark,
)

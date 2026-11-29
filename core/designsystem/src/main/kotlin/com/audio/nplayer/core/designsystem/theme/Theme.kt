package com.audio.nplayer.core.designsystem.theme

import android.content.pm.ApplicationInfo
import android.os.Build
import android.util.Log
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback

private val LocalChapterColors = staticCompositionLocalOf { LightChapterColors }
private val LocalChapterTypography = staticCompositionLocalOf { DefaultChapterTypography }
private val LocalChapterShapes = staticCompositionLocalOf { ChapterShapes() }
private val LocalChapterSpacing = staticCompositionLocalOf { ChapterSpacing() }
private val LocalChapterHaptics = staticCompositionLocalOf { ChapterHaptics.None }

/** The arguments the nearest [ChapterTheme] resolved, so [ChapterStageTheme] can repeat them in dark. */
private data class ThemeArgs(
    val trueBlack: Boolean = false,
    val dynamicColor: Boolean = false,
    val contrast: ContrastLevel? = null,
    val reducedMotion: Boolean? = null,
    val hapticsEnabled: Boolean = true,
)
private val LocalThemeArgs = staticCompositionLocalOf { ThemeArgs() }

/**
 * True when the system asks for no animations. Gate every infinite or decorative animation
 * (wave, shimmer, breathe, ghost labels, shape morph) on this explicitly; springs become snaps
 * or 150 ms crossfades.
 */
val LocalReducedMotion = staticCompositionLocalOf { false }

/**
 * Chapter theme host.
 *
 * @param darkTheme follow the system by default.
 * @param trueBlack AMOLED black surfaces (dark only).
 * @param dynamicColor Material You colours on Android 12+, otherwise the terracotta accent.
 * @param contrast palette contrast; null follows the system setting (Android 14+). Ignored with
 *   dynamic colour, whose system palette already applies contrast.
 * @param reducedMotion null follows the system "Remove animations" setting.
 * @param hapticsEnabled the single switch for every [ChapterHaptics] call.
 */
@Composable
fun ChapterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    trueBlack: Boolean = false,
    dynamicColor: Boolean = false,
    contrast: ContrastLevel? = null,
    reducedMotion: Boolean? = null,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val dynamicScheme: ColorScheme? = if (useDynamic) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }
    val contrastLevel = contrast ?: rememberContrastLevel()
    val motionReduced = reducedMotion ?: rememberReducedMotion()

    val colors = remember(darkTheme, trueBlack, dynamicScheme, contrastLevel) {
        dynamicScheme?.toChapterColors(darkTheme, trueBlack)
            ?: chapterColors(darkTheme, trueBlack, contrastLevel)
    }
    val colorScheme = remember(colors) { colors.toMaterialColorScheme() }
    val typography = remember(darkTheme) { chapterTypography(isDark = darkTheme) }
    val materialTypography = remember(typography) { typography.toMaterialTypography() }
    val shapes = remember { ChapterShapes() }
    val hapticFeedback = LocalHapticFeedback.current
    val haptics = remember(hapticFeedback, hapticsEnabled) { ChapterHaptics(hapticFeedback, hapticsEnabled) }

    if (dynamicScheme != null) {
        // Dynamic palettes are generated to pass, but Chapter's pairings differ from Material's
        // (e.g. accentText on background). Log any pair under its threshold in debug builds.
        LaunchedEffect(colors) {
            if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                ChapterContrast.failures(colors).forEach { Log.w("ChapterContrast", "Dynamic colour: $it") }
            }
        }
    }

    CompositionLocalProvider(
        LocalChapterColors provides colors,
        LocalChapterTypography provides typography,
        LocalChapterShapes provides shapes,
        LocalChapterSpacing provides ChapterSpacing(),
        LocalChapterHaptics provides haptics,
        LocalReducedMotion provides motionReduced,
        LocalThemeArgs provides ThemeArgs(trueBlack, dynamicColor, contrastLevel, motionReduced, hapticsEnabled),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = materialTypography,
            shapes = shapes.toMaterialShapes(),
        ) {
            // Icons/text outside a Surface or Scaffold (Now Playing, Search, Onboarding) would
            // otherwise default to black and vanish in dark mode.
            CompositionLocalProvider(LocalContentColor provides colors.onSurface, content = content)
        }
    }
}

/**
 * The app's dark palette, whatever the app theme: for sheets and popovers opened from the
 * always-dark Now Playing stage, so a light theme never flashes a white sheet over it
 * (redesign A4 #11). Keeps true black, dynamic colour, contrast, motion and haptics settings.
 */
@Composable
fun ChapterStageTheme(content: @Composable () -> Unit) {
    val args = LocalThemeArgs.current
    ChapterTheme(
        darkTheme = true,
        trueBlack = args.trueBlack,
        dynamicColor = args.dynamicColor,
        contrast = args.contrast,
        reducedMotion = args.reducedMotion,
        hapticsEnabled = args.hapticsEnabled,
        content = content,
    )
}

/** Accessors for Chapter tokens: `ChapterTheme.colors.accent`, etc. */
object ChapterTheme {
    val colors: ChapterColors
        @Composable @ReadOnlyComposable get() = LocalChapterColors.current
    val typography: ChapterTypography
        @Composable @ReadOnlyComposable get() = LocalChapterTypography.current
    val shapes: ChapterShapes
        @Composable @ReadOnlyComposable get() = LocalChapterShapes.current
    val spacing: ChapterSpacing
        @Composable @ReadOnlyComposable get() = LocalChapterSpacing.current
    val haptics: ChapterHaptics
        @Composable @ReadOnlyComposable get() = LocalChapterHaptics.current
    val reducedMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalReducedMotion.current
}

/**
 * Builds the M3 scheme stock components read (Appendix 3 §3.5). Every colour role is set by name,
 * so no Material baseline purple can leak into snackbars, chips, fields or indicators.
 */
internal fun ChapterColors.toMaterialColorScheme(): ColorScheme {
    // Dark: sheet + 4 % white; light: the highest tonal layer.
    val containerHigh = if (isDark) Color.White.copy(alpha = 0.04f).compositeOver(sheet) else surfaceHighest
    // Start from the matching baseline only for roles Material may add later; every known role is set.
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = onAccentContainer,
        inversePrimary = inverseAccent,
        // M3 "secondary" is used for secondary text-weight elements: a deep clay.
        secondary = onSecondaryContainer,
        onSecondary = secondaryContainer,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = onSurface,
        surface = background,
        onSurface = onSurface,
        surfaceVariant = surfaceHighest,
        onSurfaceVariant = onSurfaceMuted,
        // No M3 tonal tint: Chapter layers surfaces explicitly.
        surfaceTint = Color.Transparent,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        outline = outline,
        outlineVariant = divider,
        // Alpha is applied by the scrim token at the call site.
        scrim = Color.Black,
        surfaceBright = if (isDark) surfaceHighest else card,
        surfaceContainer = sheet,
        surfaceContainerHigh = containerHigh,
        surfaceContainerHighest = surfaceHighest,
        surfaceContainerLow = if (isDark) card else sheet,
        surfaceContainerLowest = card,
        surfaceDim = background,
    )
}

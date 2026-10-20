package com.audio.nplayer.core.designsystem.theme

import android.os.Build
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
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

private val LocalChapterColors = staticCompositionLocalOf { LightChapterColors }
private val LocalChapterTypography = staticCompositionLocalOf { DefaultChapterTypography }
private val LocalChapterShapes = staticCompositionLocalOf { ChapterShapes() }
private val LocalChapterSpacing = staticCompositionLocalOf { ChapterSpacing() }

/**
 * Chapter theme host.
 *
 * @param darkTheme follow the system by default.
 * @param trueBlack AMOLED black surfaces (dark only).
 * @param dynamicColor Material You colours on Android 12+, otherwise the terracotta accent.
 */
@Composable
fun ChapterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    trueBlack: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val dynamicScheme: ColorScheme? = if (useDynamic) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }

    val colors = remember(darkTheme, trueBlack, dynamicScheme) {
        val base = dynamicScheme?.toChapterColors(darkTheme)
            ?: if (darkTheme) DarkChapterColors else LightChapterColors
        if (darkTheme && trueBlack) base.withTrueBlack() else base
    }
    val colorScheme = remember(colors, dynamicScheme) { colors.toMaterialColorScheme(dynamicScheme) }
    val typography = DefaultChapterTypography
    val shapes = remember { ChapterShapes() }

    CompositionLocalProvider(
        LocalChapterColors provides colors,
        LocalChapterTypography provides typography,
        LocalChapterShapes provides shapes,
        LocalChapterSpacing provides ChapterSpacing(),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography.toMaterialTypography(),
            shapes = shapes.toMaterialShapes(),
        ) {
            // Icons/text outside a Surface or Scaffold (Now Playing, Search, Onboarding) would
            // otherwise default to black and vanish in dark mode.
            CompositionLocalProvider(LocalContentColor provides colors.onSurface, content = content)
        }
    }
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
}

/**
 * Builds the M3 scheme stock components read. Neutral surfaces come from Chapter tokens so
 * that M3 widgets (menus, dialogs, switches) match the card/background split.
 */
private fun ChapterColors.toMaterialColorScheme(dynamic: ColorScheme?): ColorScheme {
    val base = dynamic ?: if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = onAccentContainer,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = accentContainer,
        onSecondaryContainer = onAccentContainer,
        background = background,
        onBackground = onSurface,
        surface = background,
        onSurface = onSurface,
        onSurfaceVariant = onSurfaceMuted,
        surfaceContainerLowest = card,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = sheet,
        surfaceContainerHighest = sheet,
        surfaceVariant = progressTrack,
        outlineVariant = divider,
        error = error,
    )
}

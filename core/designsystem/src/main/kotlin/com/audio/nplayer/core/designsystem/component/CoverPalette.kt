package com.audio.nplayer.core.designsystem.component

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Colours derived from a cover, for the Now Playing background. */
@Immutable
data class CoverColors(val dominant: Color, val vibrant: Color)

/**
 * Dominant/vibrant colours of the cover (Palette, computed off the main thread from a small
 * decode). Books without art use their generated-cover colour so the screen still feels per-book.
 */
@Composable
fun rememberCoverColors(coverUri: String?, title: String): CoverColors {
    val fallback = remember(title) {
        val (bg, _) = GeneratedCoverColors.forTitle(title)
        CoverColors(bg, bg)
    }
    var colors by remember(coverUri, title) { mutableStateOf(fallback) }
    val context = LocalContext.current
    LaunchedEffect(coverUri) {
        if (coverUri == null) return@LaunchedEffect
        val request = ImageRequest.Builder(context)
            .data(coverUri)
            .size(PALETTE_SIZE_PX)
            .allowHardware(false) // Palette needs a software bitmap
            .build()
        val bitmap: Bitmap = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap() ?: return@LaunchedEffect
        val palette = withContext(Dispatchers.Default) { Palette.from(bitmap).maximumColorCount(16).generate() }
        val dominant = palette.getDominantColor(fallback.dominant.toArgb())
        colors = CoverColors(
            dominant = Color(dominant),
            vibrant = Color(palette.getVibrantColor(palette.getMutedColor(dominant))),
        )
    }
    return colors
}

private const val PALETTE_SIZE_PX = 128

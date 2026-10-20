package com.audio.nplayer.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import coil3.compose.AsyncImage
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

/**
 * Book artwork. The generated cover (initials on a title-derived colour) is always drawn
 * underneath, so it shows while loading, when there is no art, and if the image fails.
 */
@Composable
fun BookCover(
    coverUri: String?,
    title: String,
    modifier: Modifier = Modifier,
    shape: Shape = ChapterTheme.shapes.artwork,
) {
    Box(modifier.clip(shape)) {
        GeneratedCover(title = title, modifier = Modifier.fillMaxSize())
        if (coverUri != null) {
            AsyncImage(
                model = coverUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun GeneratedCover(title: String, modifier: Modifier = Modifier) {
    val colors = remember(title) { GeneratedCoverColors.forTitle(title) }
    val initials = remember(title) { initialsOf(title) }
    BoxWithConstraints(modifier.background(colors.first), contentAlignment = Alignment.Center) {
        val fontSize = with(LocalDensity.current) { (maxWidth * 0.36f).toSp() }
        Text(
            text = initials,
            color = colors.second,
            style = ChapterTheme.typography.displayTitle.copy(fontSize = fontSize, fontWeight = FontWeight.SemiBold, lineHeight = fontSize),
            maxLines = 1,
        )
    }
}

internal fun initialsOf(title: String): String =
    title.split(' ', '-', '_', ':', '.')
        .mapNotNull { word -> word.firstOrNull { it.isLetterOrDigit() } }
        .take(2)
        .joinToString("") { it.uppercase() }
        .ifEmpty { "?" }

/** Muted, original palette; the title hash picks one so a book keeps its colour. */
internal object GeneratedCoverColors {
    private val palette = listOf(
        Color(0xFF8A4B2F) to Color(0xFFFFE6DA),
        Color(0xFF3F5E5A) to Color(0xFFDDF2EE),
        Color(0xFF4B4F7A) to Color(0xFFE3E5FF),
        Color(0xFF6E5A2C) to Color(0xFFFFF0CC),
        Color(0xFF6A3F5C) to Color(0xFFFFE0F3),
        Color(0xFF2F5373) to Color(0xFFDCEBFA),
        Color(0xFF5B6B33) to Color(0xFFEDF5D6),
        Color(0xFF7A3E3E) to Color(0xFFFFE1E1),
    )

    fun forTitle(title: String): Pair<Color, Color> = palette[Math.floorMod(title.lowercase().hashCode(), palette.size)]
}

/** Full-bleed cover image for backdrops (blurring is applied by the caller's modifier). */
@Composable
fun CoverBackdrop(coverUri: String, modifier: Modifier = Modifier) {
    AsyncImage(model = coverUri, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
}

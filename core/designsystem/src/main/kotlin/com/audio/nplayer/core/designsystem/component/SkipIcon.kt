package com.audio.nplayer.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

/**
 * Skip back / forward glyph that shows the interval for every setting (redesign A4 P5).
 * 10 and 30 s use their Material Symbols; any other interval draws the circular arrow with the
 * number inside. Forward is the mirrored arrow. Never mirrored by RTL (media transport rule).
 * Decorative: the button around it carries the label.
 */
@Composable
fun SkipIcon(
    seconds: Int,
    forward: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    tint: Color = LocalContentColor.current,
) {
    val glyph = when {
        !forward && seconds == 10 -> ChapterIcons.Replay10
        !forward && seconds == 30 -> ChapterIcons.Replay30
        forward && seconds == 10 -> ChapterIcons.Forward10
        forward && seconds == 30 -> ChapterIcons.Forward30
        else -> null
    }
    if (glyph != null) {
        ChapterIconImage(glyph, contentDescription = null, modifier = modifier.size(size), tint = tint)
        return
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        ChapterIconImage(
            ChapterIcons.Replay,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size).graphicsLayer { if (forward) scaleX = -1f },
        )
        Text(
            text = seconds.toString(),
            color = tint,
            // The numeral is part of the glyph, so it does not scale with the font setting.
            style = ChapterTheme.typography.badge.merge(TextStyle(fontSize = with(LocalDensity.current) { numeralSize(size, seconds).toSp() }, lineHeight = TextUnit.Unspecified, fontWeight = FontWeight.SemiBold)),
            modifier = Modifier.graphicsLayer { translationY = size.toPx() * 0.06f },
        )
    }
}

private fun numeralSize(size: Dp, seconds: Int): Dp =
    size * if (seconds.toString().length >= 3) 0.24f else 0.30f

package com.audio.nplayer.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.R
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

const val MAX_STARS = 5

/** Five stars; tapping the current rating again clears it (null). */
@Composable
fun RatingStars(
    rating: Int?,
    onRate: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = ChapterTheme.colors.accentText,
    emptyColor: Color = ChapterTheme.colors.onSurfaceMuted,
) {
    Row(modifier.selectableGroup()) {
        for (star in 1..MAX_STARS) {
            val filled = star <= (rating ?: 0)
            Box(
                Modifier
                    .size(ChapterTheme.spacing.touchTarget)
                    .clip(CircleShape)
                    .selectable(selected = star == rating, role = Role.RadioButton) { onRate(if (star == rating) null else star) },
                contentAlignment = Alignment.Center,
            ) {
                ChapterIconImage(
                    if (filled) ChapterIcons.StarFilled else ChapterIcons.Star,
                    contentDescription = pluralStringResource(R.plurals.rating_stars, star, star),
                    tint = if (filled) color else emptyColor,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

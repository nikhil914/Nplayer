package com.audio.nplayer.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.R
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

/**
 * One chapter (or bookmark) in a list: number, title, trailing time. The current one is
 * highlighted with the accent. TalkBack reads "Chapter 4 of 23, Title, 12 minutes".
 */
@Composable
fun ChapterListRow(
    number: Int,
    count: Int,
    title: String,
    trailing: String,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = ChapterTheme.colors
    val description = stringResource(R.string.cd_chapter_row, number, count, title, trailing)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (isCurrent) colors.accentContainer else colors.card)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = listOfNotNull(description, subtitle).joinToString(", ")
                selected = isCurrent
                onClick { onClick(); true }
            }
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = number.toString(),
            style = ChapterTheme.typography.time,
            color = if (isCurrent) colors.accentText else colors.onSurfaceMuted,
            modifier = Modifier.widthIn(min = 28.dp),
        )
        Spacer(Modifier.width(12.dp))
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = ChapterTheme.typography.listTitle.copy(fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium),
                color = if (isCurrent) colors.onAccentContainer else colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            subtitle?.let {
                Text(it, style = ChapterTheme.typography.listSubtitle, color = colors.onSurfaceMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(trailing, style = ChapterTheme.typography.time, color = if (isCurrent) colors.accentText else colors.onSurfaceMuted)
    }
}

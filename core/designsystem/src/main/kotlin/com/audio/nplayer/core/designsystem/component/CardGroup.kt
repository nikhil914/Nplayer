package com.audio.nplayer.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.designsystem.theme.cardContrastBorder

/** Collects the rows of a [CardGroup]; dividers are inserted between rows automatically. */
class CardGroupScope internal constructor() {
    internal val rows = mutableListOf<@Composable () -> Unit>()

    fun row(content: @Composable () -> Unit) {
        rows += content
    }
}

/**
 * One UI "card group": an inset, 24 dp-rounded container holding related rows,
 * optionally preceded by a muted section header.
 */
@Composable
fun CardGroup(
    modifier: Modifier = Modifier,
    header: String? = null,
    content: CardGroupScope.() -> Unit,
) {
    val rows = CardGroupScope().apply(content).rows
    val spacing = ChapterTheme.spacing
    Column(modifier.fillMaxWidth().padding(horizontal = spacing.gutter)) {
        header?.let { SectionHeader(it) }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(ChapterTheme.shapes.cardGroup)
                .cardContrastBorder(ChapterTheme.shapes.cardGroup)
                .background(ChapterTheme.colors.card),
        ) {
            rows.forEachIndexed { index, row ->
                row()
                if (index < rows.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = spacing.rowHorizontal),
                        color = ChapterTheme.colors.divider,
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = ChapterTheme.typography.sectionHeader,
        color = ChapterTheme.colors.onSurfaceMuted,
        modifier = modifier
            .padding(start = ChapterTheme.spacing.rowHorizontal, top = 20.dp, bottom = 8.dp)
            .semantics { heading() },
    )
}

/** A tappable row: title, optional summary below it (One UI style), optional trailing slot. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    leadingIcon: ChapterIcon? = null,
    enabled: Boolean = true,
    /** true when the summary shows the current value (One UI tints values with the accent). */
    summaryIsValue: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val clickModifier = if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier
    RowLayout(modifier.then(clickModifier), title, summary, summaryIsValue, leadingIcon, enabled, trailing)
}

/** A row with a switch on the end. The whole row toggles (single TalkBack target). */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    leadingIcon: ChapterIcon? = null,
    enabled: Boolean = true,
) {
    val colors = ChapterTheme.colors
    RowLayout(
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
        title = title,
        summary = summary,
        summaryIsValue = false,
        leadingIcon = leadingIcon,
        enabled = enabled,
    ) {
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedTrackColor = colors.accent,
                checkedThumbColor = colors.onAccent,
                uncheckedTrackColor = colors.progressTrack,
                uncheckedBorderColor = colors.progressTrack,
                uncheckedThumbColor = colors.card,
            ),
        )
    }
}

@Composable
private fun RowLayout(
    modifier: Modifier,
    title: String,
    summary: String?,
    summaryIsValue: Boolean,
    leadingIcon: ChapterIcon?,
    enabled: Boolean,
    trailing: @Composable RowScope.() -> Unit,
) {
    val colors = ChapterTheme.colors
    val spacing = ChapterTheme.spacing
    val contentAlpha = if (enabled) 1f else 0.38f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = spacing.rowMinHeight)
            .padding(horizontal = spacing.rowHorizontal, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        leadingIcon?.let {
            ChapterIconImage(it, contentDescription = null, tint = colors.accentText.copy(alpha = contentAlpha), modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(spacing.lg))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = ChapterTheme.typography.listTitle, color = colors.onSurface.copy(alpha = contentAlpha))
            summary?.let {
                val summaryColor = if (summaryIsValue) colors.accentText else colors.onSurfaceMuted
                Text(it, style = ChapterTheme.typography.listSubtitle, color = summaryColor.copy(alpha = contentAlpha))
            }
        }
        trailing()
    }
}

package com.audio.nplayer.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.audio.nplayer.R
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.theme.ChapterMotion
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.navigation.TopTab

/**
 * Bottom navigation bar (redesign Appendix 1 §3.1): four equal cells, `sheet` surface, a 56 × 32 dp
 * `secondaryContainer` pill behind the selected icon, labels always shown, hairline on top in
 * light theme only. Reports its content height (above the system inset) through [onHeight] so the
 * mini player can float above it at any font size.
 */
@Composable
internal fun ChapterBottomBar(
    selected: TopTab,
    onSelect: (TopTab) -> Unit,
    youNeedsAttention: Boolean,
    onHeight: (Dp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChapterTheme.colors
    val density = LocalDensity.current
    Column(modifier.fillMaxWidth().background(colors.sheet).testTag(BOTTOM_BAR_TAG)) {
        if (!colors.isDark) HorizontalDivider(color = colors.divider)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = ChapterTheme.spacing.bottomBarHeight)
                .onSizeChanged { onHeight(with(density) { it.height.toDp() }) }
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopTab.entries.forEach { tab ->
                BarItem(
                    tab = tab,
                    selected = tab == selected,
                    dot = tab == TopTab.YOU && youNeedsAttention,
                    onClick = { onSelect(tab) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun BarItem(tab: TopTab, selected: Boolean, dot: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val label = stringResource(tab.labelRes)
    val description = if (dot) stringResource(R.string.tab_needs_attention, label) else label
    Column(
        modifier
            .heightIn(min = ChapterTheme.spacing.bottomBarHeight)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(top = 10.dp, bottom = 8.dp)
            .testTag(tabTag(tab)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TabIcon(tab, selected, dot)
        Spacer(Modifier.height(4.dp))
        TabLabel(label, selected)
    }
}

/** Navigation rail for wide or short windows (≥ 600 dp wide or < 480 dp tall). */
@Composable
internal fun ChapterNavigationRail(
    selected: TopTab,
    onSelect: (TopTab) -> Unit,
    youNeedsAttention: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = ChapterTheme.colors
    Column(
        modifier
            .fillMaxHeight()
            .width(ChapterTheme.spacing.railWidth)
            .background(colors.sheet)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
            .selectableGroup()
            .testTag(RAIL_TAG),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TopTab.entries.forEach { tab ->
            val isSelected = tab == selected
            val label = stringResource(tab.labelRes)
            val dot = tab == TopTab.YOU && youNeedsAttention
            val description = if (dot) stringResource(R.string.tab_needs_attention, label) else label
            Column(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(tab) })
                    .semantics { contentDescription = description }
                    .padding(vertical = 4.dp)
                    .testTag(tabTag(tab)),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TabIcon(tab, isSelected, dot)
                Spacer(Modifier.height(4.dp))
                TabLabel(label, isSelected)
            }
        }
    }
}

@Composable
private fun TabIcon(tab: TopTab, selected: Boolean, dot: Boolean) {
    val colors = ChapterTheme.colors
    val reduced = ChapterTheme.reducedMotion
    // Indicator grows from 24 to 56 dp when the tab becomes selected (150 ms).
    val width by animateDpAsState(if (selected) 56.dp else 24.dp, tween(if (reduced) 0 else ChapterMotion.SHORT, easing = ChapterMotion.Emphasized), label = "tabIndicator")
    val indicator by animateColorAsState(if (selected) colors.secondaryContainer else Color.Transparent, tween(ChapterMotion.SHORT), label = "tabIndicatorColor")
    Box(Modifier.size(56.dp, 32.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(width, 32.dp).clip(ChapterTheme.shapes.pill).background(indicator))
        ChapterIconImage(
            if (selected) tab.selectedIcon else tab.icon,
            contentDescription = null,
            tint = if (selected) colors.onSecondaryContainer else colors.onSurfaceMuted,
            modifier = Modifier.size(24.dp),
        )
        if (dot) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = 12.dp, y = 4.dp)
                    .size(6.dp)
                    .clip(ChapterTheme.shapes.pill)
                    .background(colors.accent)
                    .testTag(YOU_DOT_TAG),
            )
        }
    }
}

@Composable
private fun TabLabel(label: String, selected: Boolean) {
    val colors = ChapterTheme.colors
    Text(
        label,
        style = ChapterTheme.typography.caption,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        color = if (selected) colors.onSurface else colors.onSurfaceMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

internal fun tabTag(tab: TopTab) = "tab_${tab.name}"
internal const val BOTTOM_BAR_TAG = "bottom_bar"
internal const val RAIL_TAG = "navigation_rail"
internal const val YOU_DOT_TAG = "you_dot"


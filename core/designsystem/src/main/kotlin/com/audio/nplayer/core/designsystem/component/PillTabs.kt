package com.audio.nplayer.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.theme.ChapterMotion
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

/**
 * Horizontally scrolling, fully-rounded pill tabs (Library: Books · Authors · …).
 * The selected pill is filled with the accent; the row keeps it scrolled into view.
 */
@Composable
fun PillTabRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in labels.indices) listState.animateScrollToItem(maxOf(0, selectedIndex - 1))
    }
    val spacing = ChapterTheme.spacing
    LazyRow(
        state = listState,
        modifier = modifier.selectableGroup(),
        contentPadding = PaddingValues(horizontal = spacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        itemsIndexed(labels) { index, label ->
            Pill(label = label, selected = index == selectedIndex, onClick = { onSelect(index) })
        }
    }
}

@Composable
private fun Pill(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = ChapterTheme.colors
    val container by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.card,
        animationSpec = tween(ChapterMotion.SHORT),
        label = "pillContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) colors.onAccent else colors.onSurface,
        animationSpec = tween(ChapterMotion.SHORT),
        label = "pillContent",
    )
    // Outer box gives the 48 dp touch target; the visual pill stays 36 dp tall.
    Box(
        modifier = Modifier
            .heightIn(min = ChapterTheme.spacing.touchTarget)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = ChapterTheme.shapes.pill,
            color = container,
            contentColor = content,
            modifier = Modifier.height(ChapterTheme.spacing.pillHeight),
        ) {
            Box(Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text(label, style = ChapterTheme.typography.label)
            }
        }
    }
}

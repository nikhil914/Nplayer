package com.audio.nplayer.feature.settings.you

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.component.OnTabReselected
import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.core.designsystem.component.formatDuration
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.feature.settings.R
import com.audio.nplayer.feature.settings.navigation.YouNavigation
import com.audio.nplayer.feature.settings.servers.ServersGroup

/** Tab name used for [OnTabReselected]; matches `TopTab.YOU`. */
const val YOU_TAB = "YOU"
const val YOU_LIST_TAG = "you_list"
const val YOU_WEEK_TAG = "you_week"

@Composable
internal fun YouRoute(navigation: YouNavigation, viewModel: YouViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    YouScreen(state, navigation)
}

/** The You tab: this week's listening, bookmarks, stats, home servers, hidden books, Settings. */
@Composable
internal fun YouScreen(state: YouUiState, navigation: YouNavigation) {
    val listState = rememberLazyListState()
    OnTabReselected(YOU_TAB) { listState.animateScrollToItem(0) }
    LargeTitleScaffold(title = stringResource(R.string.you_title), tabRoot = true) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().testTag(YOU_LIST_TAG),
            state = listState,
            contentPadding = PaddingValues(top = padding.calculateTopPadding() + 8.dp, bottom = bottomContentPadding()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item("week") { WeekCard(state, onClick = navigation.onOpenStats) }
            item("listening") {
                CardGroup {
                    row {
                        ListRow(
                            stringResource(R.string.you_bookmarks),
                            summary = if (state.bookmarkCount == 0) {
                                stringResource(R.string.you_bookmarks_empty)
                            } else {
                                pluralStringResource(R.plurals.you_bookmarks_count, state.bookmarkCount, state.bookmarkCount)
                            },
                            leadingIcon = ChapterIcons.Bookmarks,
                            onClick = navigation.onOpenBookmarks,
                        )
                    }
                    row {
                        ListRow(
                            stringResource(R.string.settings_stats),
                            summary = stringResource(R.string.settings_stats_summary),
                            leadingIcon = ChapterIcons.Stats,
                            onClick = navigation.onOpenStats,
                        )
                    }
                }
            }
            item("servers") { ServersGroup() }
            item("more") {
                CardGroup {
                    row { ListRow(stringResource(R.string.settings_hidden_books), leadingIcon = ChapterIcons.Hide, onClick = navigation.onOpenHiddenBooks) }
                    row { ListRow(stringResource(R.string.settings_title), leadingIcon = ChapterIcons.Settings, onClick = navigation.onOpenSettings) }
                }
            }
        }
    }
}

@Composable
private fun WeekCard(state: YouUiState, onClick: () -> Unit) {
    val colors = ChapterTheme.colors
    val week = if (state.weekMs > 0) formatDuration(state.weekMs) else stringResource(R.string.you_week_none)
    val streak = pluralStringResource(R.plurals.stats_days, state.streakDays, state.streakDays)
    val description = stringResource(R.string.you_week_cd, week, streak)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = ChapterTheme.spacing.gutter)
            .clip(ChapterTheme.shapes.cardGroup)
            .background(colors.card)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(20.dp)
            .testTag(YOU_WEEK_TAG),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.you_this_week), style = ChapterTheme.typography.caption, color = colors.onSurfaceMuted)
                Spacer(Modifier.height(2.dp))
                Text(week, style = ChapterTheme.typography.topBarTitle, color = colors.onSurface)
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(stringResource(R.string.stats_streak), style = ChapterTheme.typography.caption, color = colors.onSurfaceMuted)
                Spacer(Modifier.height(2.dp))
                Text(streak, style = ChapterTheme.typography.listTitle, color = colors.onSurface)
            }
        }
        Spacer(Modifier.height(16.dp))
        MiniBars(state.week)
    }
}

/** Seven rounded bars, today last and in the accent; empty days show as a short track stub. */
@Composable
private fun MiniBars(days: List<Long>) {
    val accent = ChapterTheme.colors.accent
    val muted = ChapterTheme.colors.accent.copy(alpha = 0.45f)
    val track = ChapterTheme.colors.progressTrack
    val values = days.ifEmpty { List(7) { 0L } }
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Canvas(Modifier.fillMaxWidth().height(40.dp)) {
        val gap = 8.dp.toPx()
        val barW = (size.width - gap * (values.size - 1)) / values.size
        val radius = CornerRadius(barW / 4, barW / 4)
        values.forEachIndexed { i, v ->
            val x = i * (barW + gap)
            val h = if (v == 0L) 4.dp.toPx() else (size.height * v / max).coerceAtLeast(6.dp.toPx())
            val color = when {
                v == 0L -> track
                i == values.lastIndex -> accent
                else -> muted
            }
            drawRoundRect(color, Offset(x, size.height - h), Size(barW, h), radius)
        }
    }
}

package com.audio.nplayer.feature.settings.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.ListRow
import com.audio.nplayer.core.designsystem.component.SectionHeader
import com.audio.nplayer.core.designsystem.component.formatDuration
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.BookTotal
import com.audio.nplayer.core.model.DayTotal
import com.audio.nplayer.core.model.ListeningStats
import com.audio.nplayer.feature.settings.R
import java.time.LocalDate

@Composable
internal fun StatsRoute(onBack: () -> Unit, viewModel: StatsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StatsScreen(state, onBack)
}

@Composable
internal fun StatsScreen(state: StatsUiState, onBack: () -> Unit) {
    LargeTitleScaffold(title = stringResource(R.string.settings_stats), onNavigateUp = onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottomContentPadding())) {
            val stats = state.stats ?: return@LazyColumn
            if (stats.isEmpty) {
                item("empty") { EmptyState(icon = ChapterIcons.Stats, title = stringResource(R.string.stats_empty_title), body = stringResource(R.string.stats_empty_body)) }
                return@LazyColumn
            }
            item("tiles") { Tiles(stats) }
            item("chart-header") { SectionHeader(stringResource(R.string.stats_last_14_days), Modifier.padding(start = 32.dp)) }
            item("chart") { DayChart(stats.days) }
            if (stats.topBooks.isNotEmpty()) item("books") { TopBooks(stats.topBooks, state.titles) }
            item("footer") { Footer(stats) }
        }
    }
}

@Composable
private fun Tiles(stats: ListeningStats) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Tile(stringResource(R.string.stats_today), durationOrZero(stats.todayMs), Modifier.weight(1f))
        Tile(stringResource(R.string.stats_last_7_days), durationOrZero(stats.last7DaysMs), Modifier.weight(1f))
        Tile(stringResource(R.string.stats_streak), pluralStringResource(R.plurals.stats_days, stats.streakDays, stats.streakDays), Modifier.weight(1f))
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier) {
    val colors = ChapterTheme.colors
    Column(
        modifier.clip(ChapterTheme.shapes.cardGroup).background(colors.card).padding(horizontal = 12.dp, vertical = 16.dp)
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = ChapterTheme.typography.listTitle, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = ChapterTheme.typography.listSubtitle, color = colors.onSurfaceMuted, maxLines = 1)
    }
}

/** 14 bars, today in the accent colour; one TalkBack summary for the whole chart. */
@Composable
private fun DayChart(days: List<DayTotal>) {
    val colors = ChapterTheme.colors
    val max = days.maxOf { it.listenedMs }.coerceAtLeast(60_000)
    val best = days.maxBy { it.listenedMs }
    val description = stringResource(R.string.stats_chart_description, durationOrZero(days.last().listenedMs), best.date.label(), durationOrZero(best.listenedMs))
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(ChapterTheme.shapes.cardGroup).background(colors.card).padding(16.dp)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Text(durationOrZero(max), style = ChapterTheme.typography.listSubtitle, color = colors.onSurfaceMuted)
        Spacer(Modifier.height(4.dp))
        val accent = colors.accent
        val track = colors.progressTrack
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val slot = size.width / days.size
            val barWidth = slot * 0.6f
            days.forEachIndexed { i, d ->
                val h = (d.listenedMs.toFloat() / max) * size.height
                val x = i * slot + (slot - barWidth) / 2
                drawRoundRect(track, Offset(x, 0f), Size(barWidth, size.height), CornerRadius(barWidth / 2))
                if (h > 0) {
                    val color = if (i == days.lastIndex) accent else accent.copy(alpha = 0.55f)
                    drawRoundRect(color, Offset(x, size.height - h), Size(barWidth, h.coerceAtLeast(barWidth)), CornerRadius(barWidth / 2))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            days.forEach { d ->
                Text(
                    d.date.dayOfMonth.toString(),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = ChapterTheme.typography.listSubtitle,
                    color = colors.onSurfaceMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun TopBooks(books: List<BookTotal>, titles: Map<Long, String>) {
    val unknown = stringResource(R.string.stats_removed_book)
    CardGroup(header = stringResource(R.string.stats_most_listened)) {
        books.forEach { b -> row { ListRow(title = titles[b.bookId] ?: unknown, summary = formatDuration(b.listenedMs), summaryIsValue = true) } }
    }
}

@Composable
private fun Footer(stats: ListeningStats) {
    val total = stringResource(R.string.stats_all_time, durationOrZero(stats.totalMs))
    val saved = if (stats.silenceSavedMs >= 60_000) " · " + stringResource(R.string.stats_silence_saved, formatDuration(stats.silenceSavedMs)) else ""
    Text(
        total + saved,
        style = ChapterTheme.typography.listSubtitle,
        color = ChapterTheme.colors.onSurfaceMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 20.dp),
    )
}

@Composable
private fun durationOrZero(ms: Long): String = if (ms <= 0) stringResource(R.string.stats_zero) else formatDuration(ms)

private fun LocalDate.label(): String =
    java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).format(this)

internal val PreviewStats = ListeningStats(
    todayMs = 45 * 60_000L,
    last7DaysMs = 6 * 3_600_000L,
    streakDays = 5,
    days = (13 downTo 0).map { DayTotal(LocalDate.of(2026, 10, 21).minusDays(it.toLong()), listOf(0L, 20, 75, 40, 0, 90, 60, 35, 50, 0, 80, 65, 30, 45)[13 - it] * 60_000L) },
    topBooks = listOf(BookTotal(1, 9 * 3_600_000L), BookTotal(2, 4 * 3_600_000L + 20 * 60_000)),
    totalMs = 31 * 3_600_000L,
    silenceSavedMs = 42 * 60_000L,
)

@PreviewLightDark
@Composable
private fun StatsPreview() {
    ChapterTheme { StatsScreen(StatsUiState(PreviewStats, mapOf(1L to "The Long Voyage", 2L to "Harbour Lights")), {}) }
}

package com.audio.nplayer.feature.settings.you

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.database.repository.ListeningHistory
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.model.ListeningStatsCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import javax.inject.Inject

data class YouUiState(
    val loaded: Boolean = false,
    /** Listened this calendar week. */
    val weekMs: Long = 0,
    val streakDays: Int = 0,
    /** The seven days of this week; the ones after [todayIndex] are still to come. */
    val week: List<Long> = emptyList(),
    val todayIndex: Int = 6,
    /** 0 = no goal. */
    val goalMs: Long = 0,
    val bookmarkCount: Int = 0,
    val noteCount: Int = 0,
)

@HiltViewModel
class YouViewModel @Inject constructor(
    history: ListeningHistory,
    library: LibraryRepository,
    settings: SettingsRepository,
) : ViewModel() {

    internal var clock: Clock = Clock.systemDefaultZone()

    val uiState: StateFlow<YouUiState> = combine(history.sessions, library.allBookmarks, settings.weeklyGoalMinutes) { sessions, bookmarks, goal ->
        val stats = ListeningStatsCalculator.compute(sessions, clock.millis(), clock.zone)
        YouUiState(
            loaded = true,
            weekMs = stats.weekMs,
            streakDays = stats.streakDays,
            week = stats.week.map { it.listenedMs },
            todayIndex = stats.week.indexOfFirst { it.date == stats.days.last().date },
            goalMs = goal * 60_000L,
            bookmarkCount = bookmarks.size,
            noteCount = bookmarks.count { !it.note.isNullOrBlank() },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), YouUiState())
}

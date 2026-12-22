package com.audio.nplayer.feature.settings.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.database.repository.ListeningHistory
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.model.ListeningStats
import com.audio.nplayer.core.model.ListeningStatsCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

data class StatsUiState(
    val stats: ListeningStats? = null,
    /** Titles for [ListeningStats.topBooks]. */
    val titles: Map<Long, String> = emptyMap(),
    /** Minutes per calendar week; 0 = no goal. */
    val weeklyGoalMinutes: Int = 0,
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    history: ListeningHistory,
    library: LibraryRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    /** Replaced in tests. */
    internal var clock: Clock = Clock.systemDefaultZone()

    val uiState: StateFlow<StatsUiState> = combine(history.sessions, library.books, settings.weeklyGoalMinutes) { sessions, books, goal ->
        StatsUiState(
            stats = ListeningStatsCalculator.compute(sessions, clock.millis(), clock.zone),
            titles = books.associate { it.book.id to it.book.title },
            weeklyGoalMinutes = goal,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun setWeeklyGoal(minutes: Int) {
        viewModelScope.launch { settings.setWeeklyGoalMinutes(minutes) }
    }
}

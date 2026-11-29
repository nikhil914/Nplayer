package com.audio.nplayer.feature.settings.you

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.database.repository.ListeningHistory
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
    /** Listened in the last 7 days. */
    val weekMs: Long = 0,
    val streakDays: Int = 0,
    /** The last 7 days, oldest first, today last. */
    val week: List<Long> = emptyList(),
    val bookmarkCount: Int = 0,
    val noteCount: Int = 0,
)

@HiltViewModel
class YouViewModel @Inject constructor(
    history: ListeningHistory,
    library: LibraryRepository,
) : ViewModel() {

    internal var clock: Clock = Clock.systemDefaultZone()

    val uiState: StateFlow<YouUiState> = combine(history.sessions, library.allBookmarks) { sessions, bookmarks ->
        val stats = ListeningStatsCalculator.compute(sessions, clock.millis(), clock.zone)
        YouUiState(
            loaded = true,
            weekMs = stats.last7DaysMs,
            streakDays = stats.streakDays,
            week = stats.days.takeLast(7).map { it.listenedMs },
            bookmarkCount = bookmarks.size,
            noteCount = bookmarks.count { !it.note.isNullOrBlank() },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), YouUiState())
}

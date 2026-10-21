package com.audio.nplayer.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.model.PlaybackSettings
import com.audio.nplayer.core.model.SleepSettings
import com.audio.nplayer.core.model.SleepTimerState
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.NowPlaying
import com.audio.nplayer.core.model.SeekJump
import com.audio.nplayer.core.model.SpeedScope
import com.audio.nplayer.core.model.indexAtGlobal
import com.audio.nplayer.core.transcript.Transcripts
import kotlinx.coroutines.flow.MutableStateFlow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlayerUiState(
    val nowPlaying: NowPlaying? = null,
    val chapters: List<Chapter> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val currentChapterIndex: Int = -1,
    val sleepTimer: SleepTimerState = SleepTimerState.Off,
    val sleepDefaultMinutes: Int = SleepSettings().defaultMinutes,
    val skipBackMs: Long = PlaybackSettings().skipBackMs,
    val skipForwardMs: Long = PlaybackSettings().skipForwardMs,
    val skipSilence: Boolean = false,
    val voiceBoostDb: Int = 0,
    /** Shown when the book has ended and the library has the next book of its series. */
    val nextInSeries: Book? = null,
) {
    val currentChapter: Chapter? get() = chapters.getOrNull(currentChapterIndex)

    /** Position inside the current chapter (falls back to the whole book if chapters aren't loaded). */
    val chapterPositionMs: Long
        get() = (nowPlaying?.globalPositionMs ?: 0) - (currentChapter?.globalStartMs ?: 0)

    val chapterDurationMs: Long get() = currentChapter?.durationMs ?: (nowPlaying?.totalDurationMs ?: 0)
}

/** Shared by the mini player and Now Playing. Talks to playback only via [PlayerConnection]. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val connection: PlayerConnection,
    private val repository: LibraryRepository,
    private val settings: SettingsRepository,
    private val transcripts: Transcripts,
) : ViewModel() {

    private val bookId: Flow<Long?> = connection.nowPlaying.map { it?.bookId }.distinctUntilChanged()

    private val nextInSeries: Flow<Book?> = connection.nowPlaying
        .map { now -> now?.bookId?.takeIf { now.isEnded } }
        .distinctUntilChanged()
        .mapLatest { id -> id?.let { runCatching { repository.nextInSeries(it) }.getOrNull() } }

    private val extras: Flow<PlayerExtras> = combine(connection.sleepTimer, settings.sleepSettings, settings.playbackSettings) { timer, sleep, playback ->
        PlayerExtras(timer, sleep.defaultMinutes, playback.skipBackMs, playback.skipForwardMs, playback.skipSilence, playback.voiceBoostDb)
    }

    val uiState: StateFlow<PlayerUiState> = combine(
        connection.nowPlaying,
        bookId.flatMapLatest { id -> id?.let(repository::observeChapters) ?: flowOf(emptyList()) },
        bookId.flatMapLatest { id -> id?.let(repository::observeBookmarks) ?: flowOf(emptyList()) },
        extras,
        nextInSeries,
    ) { now, chapters, bookmarks, x, next ->
        PlayerUiState(
            nowPlaying = now,
            chapters = chapters,
            bookmarks = bookmarks,
            currentChapterIndex = if (now == null) -1 else chapters.indexAtGlobal(now.globalPositionMs),
            sleepTimer = x.sleepTimer,
            sleepDefaultMinutes = x.sleepDefaultMinutes,
            skipBackMs = x.skipBackMs,
            skipForwardMs = x.skipForwardMs,
            skipSilence = x.skipSilence,
            voiceBoostDb = x.voiceBoostDb,
            nextInSeries = next,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerUiState())

    private data class PlayerExtras(
        val sleepTimer: SleepTimerState,
        val sleepDefaultMinutes: Int,
        val skipBackMs: Long,
        val skipForwardMs: Long,
        val skipSilence: Boolean,
        val voiceBoostDb: Int,
    )

    val seekJumps: Flow<SeekJump> = connection.seekJumps

    // "Text" in Now Playing: the on-device transcript of the current book, kept ahead of playback
    // only while it's on screen.
    private val showText = MutableStateFlow(false)
    private val textRetry = MutableStateFlow(0)

    val transcript: StateFlow<TranscriptUi> = combine(showText, bookId, textRetry) { show, id, _ -> show to id }
        .flatMapLatest { (show, id) ->
            if (!show || id == null) {
                flowOf(TranscriptUi(visible = show))
            } else {
                combine(
                    transcripts.lines(id),
                    transcripts.follow(id) { connection.nowPlaying.value?.globalPositionMs ?: 0 },
                ) { lines, status -> TranscriptUi(visible = true, status = status, lines = lines) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TranscriptUi())

    fun setTextVisible(visible: Boolean) {
        showText.value = visible
    }

    fun retryText() {
        textRetry.value++
    }

    fun downloadTextLanguage(language: String) {
        viewModelScope.launch {
            transcripts.downloadLanguage(language)
            retryText()
        }
    }

    fun playPause() = connection.playPause()
    fun skipBack() = connection.skipBack()
    fun skipForward() = connection.skipForward()
    fun nextChapter() = connection.skipToNextChapter()
    fun previousChapter() = connection.skipToPreviousChapter()
    fun undo(jump: SeekJump) = connection.undoJump(jump)

    /** Scrub within the current chapter (or the whole book in book mode). */
    fun seekTo(globalMs: Long) = connection.seekToGlobal(globalMs)
    fun playChapter(chapter: Chapter) = connection.seekToGlobal(chapter.globalStartMs)
    fun playBookmark(bookmark: Bookmark) = connection.seekToGlobal(bookmark.globalPositionMs)
    fun setSpeed(speed: Float, scope: SpeedScope) = connection.setSpeed(speed, scope)
    fun addBookmark(note: String? = null) = connection.addBookmark(note)
    fun setRepeatChapter(enabled: Boolean) = connection.setRepeatChapter(enabled)
    fun restart() = uiState.value.nowPlaying?.bookId?.let(connection::restartBook)
    fun playNextInSeries() = uiState.value.nextInSeries?.id?.let { connection.playBook(it) }

    fun setSleepTimer(minutes: Int) = connection.setSleepTimer(minutes)
    fun setSleepTimerEndOfChapter() = connection.setSleepTimerEndOfChapter()
    fun cancelSleepTimer() = connection.cancelSleepTimer()
    fun extendSleepTimer() = connection.extendSleepTimer()

    fun setSkipSilence(enabled: Boolean) {
        viewModelScope.launch { settings.setSkipSilence(enabled) }
    }

    /** Quick toggle from Now Playing: on = +6 dB (finer steps live in Settings → Sound). */
    fun setVoiceBoost(on: Boolean) {
        viewModelScope.launch { settings.setVoiceBoost(if (on) QUICK_BOOST_DB else 0) }
    }

    private companion object {
        const val QUICK_BOOST_DB = 6
    }

    fun updateBookmark(bookmark: Bookmark, title: String, note: String) {
        viewModelScope.launch { repository.updateBookmark(bookmark.id, title, note) }
    }

    fun deleteBookmark(bookmark: Bookmark) {
        viewModelScope.launch { repository.deleteBookmark(bookmark.id) }
    }
}

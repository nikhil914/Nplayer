package com.audio.nplayer.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryActions
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.database.repository.ListeningHistory
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.datastore.SpeedMemory
import com.audio.nplayer.core.model.EqualizerPreset
import com.audio.nplayer.core.model.PlaybackSettings
import com.audio.nplayer.core.model.SleepSettings
import com.audio.nplayer.core.model.SleepTimerState
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.FinishSummary
import com.audio.nplayer.core.model.HistoryPoint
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
    val monoAudio: Boolean = false,
    val equalizer: EqualizerPreset = EqualizerPreset.OFF,
    /** "Black player background" (Settings › Display). */
    val blackStage: Boolean = false,
    val defaultSpeed: Float = 1f,
    /** Long-press on Speed toggles between 1× and this. */
    val lastCustomSpeed: Float = SpeedMemory().lastCustomSpeed,
    /** The speed popover's remembered scope. */
    val speedAllBooks: Boolean = false,
    /** Shown when the book has ended and the library has the next book of its series. */
    val nextInSeries: Book? = null,
    /** The listener's rating and note, for the finished screen. */
    val rating: Int? = null,
    val reviewNote: String? = null,
    val finish: FinishSummary? = null,
    /** Earlier places in this book, newest first. */
    val history: List<HistoryPoint> = emptyList(),
) {
    val currentChapter: Chapter? get() = chapters.getOrNull(currentChapterIndex)

    /** Position inside the current chapter (falls back to the whole book if chapters aren't loaded). */
    val chapterPositionMs: Long
        get() = (nowPlaying?.globalPositionMs ?: 0) - (currentChapter?.globalStartMs ?: 0)

    val chapterDurationMs: Long get() = currentChapter?.durationMs ?: (nowPlaying?.totalDurationMs ?: 0)

    /** True when any sound effect differs from the plain default (dot on the Sound slot). */
    val anySoundEffect: Boolean get() = skipSilence || voiceBoostDb > 0 || monoAudio || equalizer != EqualizerPreset.OFF
}

/** Shared by the mini player and Now Playing. Talks to playback only via [PlayerConnection]. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val connection: PlayerConnection,
    private val repository: LibraryRepository,
    private val settings: SettingsRepository,
    private val transcripts: Transcripts,
    private val listening: ListeningHistory,
    private val library: LibraryActions,
) : ViewModel() {

    private val bookId: Flow<Long?> = connection.nowPlaying.map { it?.bookId }.distinctUntilChanged()

    private val nextInSeries: Flow<Book?> = connection.nowPlaying
        .map { now -> now?.bookId?.takeIf { now.isEnded } }
        .distinctUntilChanged()
        .mapLatest { id -> id?.let { runCatching { repository.nextInSeries(it) }.getOrNull() } }

    private val aboutBook: Flow<AboutBook> = bookId.flatMapLatest { id ->
        if (id == null) return@flatMapLatest flowOf(AboutBook())
        combine(repository.observeBook(id), listening.finish(id), listening.positions(id), nextInSeries) { book, finish, positions, next ->
            AboutBook(book?.rating, book?.reviewNote, finish, positions, next)
        }
    }

    private val extras: Flow<PlayerExtras> = combine(
        connection.sleepTimer,
        settings.sleepSettings,
        settings.playbackSettings,
        settings.displaySettings,
        settings.speedMemory,
    ) { timer, sleep, playback, display, speed ->
        PlayerExtras(timer, sleep.defaultMinutes, playback, display.blackStage, speed)
    }

    val uiState: StateFlow<PlayerUiState> = combine(
        connection.nowPlaying,
        bookId.flatMapLatest { id -> id?.let(repository::observeChapters) ?: flowOf(emptyList()) },
        bookId.flatMapLatest { id -> id?.let(repository::observeBookmarks) ?: flowOf(emptyList()) },
        extras,
        aboutBook,
    ) { now, chapters, bookmarks, x, about ->
        PlayerUiState(
            nowPlaying = now,
            chapters = chapters,
            bookmarks = bookmarks,
            currentChapterIndex = if (now == null) -1 else chapters.indexAtGlobal(now.globalPositionMs),
            sleepTimer = x.sleepTimer,
            sleepDefaultMinutes = x.sleepDefaultMinutes,
            skipBackMs = x.playback.skipBackMs,
            skipForwardMs = x.playback.skipForwardMs,
            skipSilence = x.playback.skipSilence,
            voiceBoostDb = x.playback.voiceBoostDb,
            monoAudio = x.playback.monoAudio,
            equalizer = x.playback.equalizer,
            blackStage = x.blackStage,
            defaultSpeed = x.playback.defaultSpeed,
            lastCustomSpeed = x.speedMemory.lastCustomSpeed,
            speedAllBooks = x.speedMemory.allBooks,
            nextInSeries = about.next,
            rating = about.rating,
            reviewNote = about.note,
            finish = about.finish,
            history = about.positions,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerUiState())

    private data class AboutBook(
        val rating: Int? = null,
        val note: String? = null,
        val finish: FinishSummary? = null,
        val positions: List<HistoryPoint> = emptyList(),
        val next: Book? = null,
    )

    private data class PlayerExtras(
        val sleepTimer: SleepTimerState,
        val sleepDefaultMinutes: Int,
        val playback: PlaybackSettings,
        val blackStage: Boolean,
        val speedMemory: SpeedMemory,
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
    fun setSpeed(speed: Float, scope: SpeedScope) {
        connection.setSpeed(speed, scope)
        if (kotlin.math.abs(speed - 1f) > 0.001f) {
            viewModelScope.launch { settings.updateSpeedMemory { it.copy(lastCustomSpeed = speed) } }
        }
    }

    /** The speed popover's "This book only / All books" choice, remembered for next time. */
    fun setSpeedScopeAllBooks(allBooks: Boolean) {
        viewModelScope.launch { settings.updateSpeedMemory { it.copy(allBooks = allBooks) } }
    }

    /** Long-press skip: jump by [deltaMs] (± 2 min) on the global timeline, with undo. */
    fun seekBy(deltaMs: Long) {
        val now = uiState.value.nowPlaying ?: return
        connection.seekToGlobal((now.globalPositionMs + deltaMs).coerceIn(0, now.totalDurationMs))
    }

    /** Sleep-timer undo after a long-press turned it off: start again with what was left. */
    fun restoreSleepTimer(minutes: Int) = if (minutes <= 0) connection.setSleepTimerEndOfChapter() else connection.setSleepTimer(minutes)
    fun addBookmark(note: String? = null) = connection.addBookmark(note)
    fun setRepeatChapter(enabled: Boolean) = connection.setRepeatChapter(enabled)
    fun restart() = uiState.value.nowPlaying?.bookId?.let(connection::restartBook)
    fun playNextInSeries() = uiState.value.nextInSeries?.id?.let { connection.playBook(it) }

    fun setSleepTimer(minutes: Int) = connection.setSleepTimer(minutes)
    fun setSleepTimerEndOfChapter() = connection.setSleepTimerEndOfChapter()
    fun cancelSleepTimer() = connection.cancelSleepTimer()
    fun extendSleepTimer() = connection.extendSleepTimer()

    fun addSleepMinutes() = connection.addSleepMinutes()

    fun setRating(rating: Int?) {
        val id = uiState.value.nowPlaying?.bookId ?: return
        viewModelScope.launch { library.setRating(id, rating) }
    }

    fun setReviewNote(note: String) {
        val id = uiState.value.nowPlaying?.bookId ?: return
        viewModelScope.launch { library.setReviewNote(id, note) }
    }

    fun setSkipSilence(enabled: Boolean) {
        viewModelScope.launch { settings.setSkipSilence(enabled) }
    }

    /** Voice boost level from the Sound sheet: one of [PlaybackSettings.VOICE_BOOST_STEPS]. */
    fun setVoiceBoostDb(db: Int) {
        viewModelScope.launch { settings.setVoiceBoost(db) }
    }

    fun setMonoAudio(enabled: Boolean) {
        viewModelScope.launch { settings.setMonoAudio(enabled) }
    }

    fun setEqualizer(preset: EqualizerPreset) {
        viewModelScope.launch { settings.setEqualizer(preset) }
    }

    /** Sound sheet "Reset": every effect back to off. */
    fun resetSound() {
        viewModelScope.launch {
            settings.setSkipSilence(false)
            settings.setVoiceBoost(0)
            settings.setMonoAudio(false)
            settings.setEqualizer(EqualizerPreset.OFF)
        }
    }

    fun updateBookmark(bookmark: Bookmark, title: String, note: String) {
        viewModelScope.launch { repository.updateBookmark(bookmark.id, title, note) }
    }

    fun deleteBookmark(bookmark: Bookmark) {
        viewModelScope.launch { repository.deleteBookmark(bookmark.id) }
    }
}

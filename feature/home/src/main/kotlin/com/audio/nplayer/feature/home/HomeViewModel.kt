package com.audio.nplayer.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryActions
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.database.repository.ListeningHistory
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.media.logic.AutoSleepRule
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.LibraryFilter
import com.audio.nplayer.core.model.ListeningStatsCalculator
import com.audio.nplayer.core.model.SleepTimerState
import com.audio.nplayer.core.remote.RemoteLibrary
import com.audio.nplayer.core.remote.RemoteSync
import com.audio.nplayer.core.scanner.LibraryRootsManager
import com.audio.nplayer.core.scanner.LibraryScanner
import com.audio.nplayer.core.scanner.ScanState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject

/** At most one card above "Also in progress" (Appendix 1 §4.5). */
sealed interface HomeNotice {
    data class Scanning(val booksFound: Int) : HomeNotice
    data object ScanFailed : HomeNotice
    data class SyncFailed(val server: String) : HomeNotice
}

/** Moon button next to Resume. */
data class HomeSleep(
    /** Running timer: whole minutes left (null = off); end of chapter shows its own label. */
    val minutesLeft: Int? = null,
    val endOfChapter: Boolean = false,
    /** Inside the night-hours window: the moon becomes the filled option. */
    val night: Boolean = false,
    val defaultMinutes: Int = 30,
) {
    val running: Boolean get() = minutesLeft != null || endOfChapter
}

data class HomeUiState(
    val loading: Boolean = true,
    val content: HomeContent = HomeContent(),
    /** Whole-book progress split by chapter for the hero (0–1 ends); empty draws a plain bar. */
    val heroSegments: List<Float> = emptyList(),
    /** Current chapter of a loaded hero book ("Ch 12 · Wormholes"); number is 1-based, 0 = no number. */
    val heroChapterTitle: String? = null,
    val heroChapterNumber: Int = 0,
    val weekMs: Long = 0,
    val notice: HomeNotice? = null,
    val dozedOff: DozedOff? = null,
    val sleep: HomeSleep = HomeSleep(),
    val hiddenSections: Set<HomeSection> = emptySet(),
    val greeting: Greeting = Greeting.MORNING,
    val defaultSpeed: Float = 1f,
)

enum class Greeting { MORNING, AFTERNOON, EVENING }

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: LibraryRepository,
    private val actions: LibraryActions,
    private val history: ListeningHistory,
    private val player: PlayerConnection,
    private val settings: SettingsRepository,
    private val scanner: LibraryScanner,
    private val rootsManager: LibraryRootsManager,
    remote: RemoteLibrary,
    private val sync: RemoteSync,
) : ViewModel() {

    /** Runtime permission for "Scan device storage". */
    val deviceStoragePermission: String get() = rootsManager.deviceStoragePermission

    private val content: Flow<HomeContent> = combine(repository.books, player.nowPlaying, repository.allBookmarks) { books, now, marks ->
        HomeLogic.build(books, now, marks, System.currentTimeMillis())
    }

    private val heroChapters: Flow<List<Chapter>> = content.map { it.hero?.item?.book?.id }.distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else repository.observeChapters(id) }

    private val weekMs: Flow<Long> = history.sessions.map { sessions ->
        ListeningStatsCalculator.compute(sessions, System.currentTimeMillis(), java.time.ZoneId.systemDefault()).weekMs
    }

    private val notice: Flow<HomeNotice?> = combine(scanner.state, remote.serverList) { scan, servers ->
        when {
            scan is ScanState.Failed -> HomeNotice.ScanFailed
            servers.any { it.lastError != null } -> HomeNotice.SyncFailed(servers.first { it.lastError != null }.name)
            scan is ScanState.Running -> HomeNotice.Scanning(scan.booksFound)
            else -> null
        }
    }

    /** Re-reads the clock for the moon's minutes and the night window. */
    private val ticks: Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(TICK_MS)
        }
    }

    private val sleep: Flow<HomeSleep> = combine(player.sleepTimer, settings.sleepSettings, settings.automationSettings, ticks) { timer, sleep, auto, _ ->
        val minute = LocalTime.now().let { it.hour * 60 + it.minute }
        HomeSleep(
            minutesLeft = (timer as? SleepTimerState.Countdown)?.let { ((it.remainingAt(android.os.SystemClock.elapsedRealtime()) + 59_999) / 60_000).toInt() },
            endOfChapter = timer is SleepTimerState.EndOfChapter,
            night = AutoSleepRule.inWindow(minute, auto.autoSleepFromMinute, auto.autoSleepUntilMinute),
            defaultMinutes = sleep.defaultMinutes,
        )
    }

    private val dozedOff: Flow<DozedOff?> = combine(history.sleepStops, repository.books, ticks) { stops, books, _ ->
        HomeLogic.dozedOff(stops, books, System.currentTimeMillis())
    }.distinctUntilChanged()

    private val cards: Flow<Pair<HomeNotice?, DozedOff?>> = combine(notice, dozedOff, ::Pair)

    private val extras = combine(weekMs, cards, sleep, settings.homeHiddenSections, settings.playbackSettings) { week, (n, dozed), s, hidden, playback ->
        Extras(week, n, dozed, s, hidden.mapNotNull { name -> HomeSection.entries.firstOrNull { it.name == name } }.toSet(), playback.defaultSpeed)
    }

    val uiState: StateFlow<HomeUiState> = combine(content, heroChapters, player.nowPlaying, extras) { c, chapters, now, x ->
        HomeUiState(
            loading = false,
            content = c,
            heroSegments = segmentEnds(chapters, c.hero?.item?.book?.totalDurationMs ?: 0),
            heroChapterTitle = now?.takeIf { it.bookId == c.hero?.item?.book?.id }?.chapterTitle,
            heroChapterNumber = now?.takeIf { it.bookId == c.hero?.item?.book?.id && it.chapterCount > 1 }?.let { it.chapterIndex + 1 } ?: 0,
            weekMs = x.weekMs,
            notice = x.notice,
            dozedOff = x.dozedOff,
            sleep = x.sleep,
            hiddenSections = x.hidden,
            greeting = greetingFor(LocalTime.now().hour),
            defaultSpeed = x.defaultSpeed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun onHeroAction() {
        val hero = uiState.value.content.hero ?: return
        val id = hero.item.book.id
        when (hero.action) {
            HeroAction.PAUSE, HeroAction.RESUME -> if (hero.isLoaded) player.playPause() else player.playBook(id)
            HeroAction.PLAY, HeroAction.TRY_AGAIN -> player.playBook(id)
            HeroAction.START_AGAIN -> player.restartBook(id)
        }
    }

    /** Moon: resume (or start) the hero book with the default sleep timer — one tap. */
    fun resumeWithSleepTimer() {
        val state = uiState.value
        val hero = state.content.hero ?: return
        val playing = hero.isLoaded && hero.action == HeroAction.PAUSE
        if (!playing) {
            if (hero.action == HeroAction.START_AGAIN) player.restartBook(hero.item.book.id) else player.playBook(hero.item.book.id)
        }
        player.setSleepTimer(state.sleep.defaultMinutes)
    }

    fun play(bookId: Long) = player.playBook(bookId)

    fun playBookmark(entry: BookmarkEntry) = player.playBook(entry.bookmark.bookId, entry.bookmark.globalPositionMs)

    /** Back to a place from before the listener fell asleep. */
    fun playFromSleepStop(positionMs: Long) {
        val bookId = uiState.value.dozedOff?.stop?.bookId ?: return
        player.playBook(bookId, positionMs)
        dismissSleepStop()
    }

    fun dismissSleepStop() {
        val bookId = uiState.value.dozedOff?.stop?.bookId ?: return
        viewModelScope.launch { history.clearSleepStop(bookId) }
    }

    /** "See all" on Also in progress: Library › Books opens filtered to In progress. */
    fun filterLibraryInProgress() {
        viewModelScope.launch {
            settings.setLibraryPrefs(settings.libraryPrefs.first().copy(filter = LibraryFilter.IN_PROGRESS))
        }
    }

    fun markFinished(bookId: Long) {
        viewModelScope.launch { actions.markFinished(listOf(bookId)) }
    }

    fun setSectionVisible(section: HomeSection, visible: Boolean) {
        viewModelScope.launch { settings.setHomeSectionVisible(section.name, visible) }
    }

    fun rescan() = scanner.requestScan(full = false)

    fun retryNotice() {
        when (uiState.value.notice) {
            HomeNotice.ScanFailed -> scanner.requestScan(full = false)
            is HomeNotice.SyncFailed -> sync.syncNow()
            else -> Unit
        }
    }

    fun addFolder(treeUri: String) {
        viewModelScope.launch { if (rootsManager.addFolder(treeUri)) settings.setOnboardingCompleted(true) }
    }

    fun onStoragePermission(granted: Boolean) {
        if (!granted) return
        viewModelScope.launch { rootsManager.enableDeviceStorage() }
    }

    private data class Extras(val weekMs: Long, val notice: HomeNotice?, val dozedOff: DozedOff?, val sleep: HomeSleep, val hidden: Set<HomeSection>, val defaultSpeed: Float)

    companion object {
        fun greetingFor(hour: Int): Greeting = when (hour) {
            in 5..11 -> Greeting.MORNING
            in 12..17 -> Greeting.AFTERNOON
            else -> Greeting.EVENING
        }

        /** Chapter ends as fractions of the book, for the segmented bar. */
        fun segmentEnds(chapters: List<Chapter>, totalMs: Long): List<Float> {
            if (chapters.size < 2 || totalMs <= 0 || chapters.size > MAX_SEGMENTS) return emptyList()
            return chapters.drop(1).map { (it.globalStartMs.toFloat() / totalMs).coerceIn(0f, 1f) } + 1f
        }

        private const val MAX_SEGMENTS = 60
        private const val TICK_MS = 15_000L
    }
}

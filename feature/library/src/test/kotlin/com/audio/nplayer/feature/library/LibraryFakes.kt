package com.audio.nplayer.feature.library

import com.audio.nplayer.core.database.repository.LibraryActions
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.model.DisplaySettings
import com.audio.nplayer.core.model.PlaybackSettings
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.model.ThemeMode
import com.audio.nplayer.core.model.NowPlaying
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.model.SeekJump
import com.audio.nplayer.core.model.SpeedScope
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookDetailsEdit
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.ChapterHit
import com.audio.nplayer.core.model.CollectionSummary
import com.audio.nplayer.core.model.FileListItem
import com.audio.nplayer.core.model.LibraryPrefs
import com.audio.nplayer.core.model.LibraryRoot
import com.audio.nplayer.core.scanner.BookFilesManager
import com.audio.nplayer.core.scanner.LibraryRootsManager
import com.audio.nplayer.core.scanner.LibraryScanner
import com.audio.nplayer.core.scanner.ScanState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

internal class FakeRepository(override val books: Flow<List<BookListItem>>) : LibraryRepository {
    override val roots: Flow<List<LibraryRoot>> = MutableStateFlow(emptyList())
    override val bookCount: Flow<Int> = MutableStateFlow(0)
    override fun observeBook(id: Long): Flow<Book?> = MutableStateFlow(null)
    override fun observeChapters(bookId: Long): Flow<List<Chapter>> = MutableStateFlow(emptyList())
    override fun observeBookmarks(bookId: Long): Flow<List<Bookmark>> = MutableStateFlow(emptyList())
    override suspend fun updateBookmark(id: Long, title: String?, note: String?) = Unit
    override suspend fun deleteBookmark(id: Long) = Unit
    override suspend fun nextInSeries(bookId: Long): Book? = null
}

internal class FakeScanner(override val state: Flow<ScanState>) : LibraryScanner {
    val requests = mutableListOf<Boolean>()
    override fun requestScan(full: Boolean, userStarted: Boolean) { requests += full }
}

internal class FakeRootsManager : LibraryRootsManager {
    val added = mutableListOf<String>()
    override suspend fun addFolder(treeUri: String): Boolean { added += treeUri; return true }
    override suspend fun enableDeviceStorage() = Unit
    override suspend fun remove(root: LibraryRoot) = Unit
    override val deviceStoragePermission: String = "android.permission.READ_MEDIA_AUDIO"
}

/** Records every call as "name:args" so tests can assert on intent. */
internal class FakeActions : LibraryActions {
    val calls = mutableListOf<String>()
    override val collections = MutableStateFlow<List<CollectionSummary>>(emptyList())
    override val files = MutableStateFlow<List<FileListItem>>(emptyList())
    override val hiddenBooks = MutableStateFlow<List<Book>>(emptyList())
    var chapterHits: List<ChapterHit> = emptyList()

    override fun collectionName(id: Long): Flow<String?> = MutableStateFlow("c$id")
    override fun collectionBookIds(id: Long): Flow<List<Long>> = MutableStateFlow(emptyList())
    override suspend fun createCollection(name: String, bookIds: List<Long>): Long { calls += "create:$name:$bookIds"; return 1 }
    override suspend fun renameCollection(id: Long, name: String) { calls += "rename:$id:$name" }
    override suspend fun deleteCollection(id: Long) { calls += "deleteCollection:$id" }
    override suspend fun addToCollection(id: Long, bookIds: List<Long>) { calls += "add:$id:$bookIds" }
    override suspend fun removeFromCollection(id: Long, bookIds: List<Long>) { calls += "removeFrom:$id:$bookIds" }
    override suspend fun searchChapters(query: String, limit: Int): List<ChapterHit> = chapterHits
    override suspend fun setFavorite(bookId: Long, favorite: Boolean) { calls += "favorite:$bookId:$favorite" }
    override suspend fun setHidden(bookIds: List<Long>, hidden: Boolean) { calls += "hidden:$bookIds:$hidden" }
    override suspend fun markFinished(bookIds: List<Long>) { calls += "finished:$bookIds" }
    override suspend fun markUnfinished(bookIds: List<Long>) { calls += "unfinished:$bookIds" }
    override suspend fun resetProgress(bookIds: List<Long>) { calls += "reset:$bookIds" }
    override suspend fun updateDetails(bookId: Long, edit: BookDetailsEdit) { calls += "update:$bookId" }
    override suspend fun removeFromLibrary(bookIds: List<Long>) { calls += "remove:$bookIds" }
}

internal class FakeFiles(private val deletable: Set<Long> = emptySet()) : BookFilesManager {
    override suspend fun importCover(bookId: Long, imageUri: String): String = "cover://$bookId"
    override suspend fun folderImages(bookId: Long): List<String> = emptyList()
    override suspend fun canDelete(bookId: Long): Boolean = bookId in deletable
    override suspend fun deleteFromDevice(bookIds: List<Long>): List<Long> = bookIds.filter { it in deletable }
}

internal class FakeSettings : SettingsRepository {
    val automation = MutableStateFlow(com.audio.nplayer.core.model.AutomationSettings())
    override val automationSettings: Flow<com.audio.nplayer.core.model.AutomationSettings> = automation
    override suspend fun updateAutomation(change: (com.audio.nplayer.core.model.AutomationSettings) -> com.audio.nplayer.core.model.AutomationSettings) { automation.value = change(automation.value) }
    override val displaySettings: Flow<DisplaySettings> = MutableStateFlow(DisplaySettings())
    override val onboardingCompleted: Flow<Boolean> = MutableStateFlow(true)
    override val playbackSettings: Flow<PlaybackSettings> = MutableStateFlow(PlaybackSettings())
    override val libraryPrefs = MutableStateFlow(LibraryPrefs())
    override val recentSearches = MutableStateFlow<List<String>>(emptyList())
    override val sleepSettings = MutableStateFlow(com.audio.nplayer.core.model.SleepSettings())
    override val libraryTabs = MutableStateFlow(com.audio.nplayer.core.model.LibraryTab.Default)
    override suspend fun setSkipIntervals(backMs: Long, forwardMs: Long) = Unit
    override suspend fun setAllowExternalStart(allowed: Boolean) = Unit
    override suspend fun setSkipSilence(enabled: Boolean) = Unit
    override suspend fun setVoiceBoost(db: Int) = Unit
    override suspend fun setMonoAudio(enabled: Boolean) = Unit
    override suspend fun setEqualizer(preset: com.audio.nplayer.core.model.EqualizerPreset) = Unit
    override val rescanOnStart = MutableStateFlow(true)
    override suspend fun setRescanOnStart(enabled: Boolean) { rescanOnStart.value = enabled }
    override suspend fun setAutoRewind(mode: com.audio.nplayer.core.model.AutoRewindMode, fixedMs: Long) = Unit
    override suspend fun setSleepSettings(settings: com.audio.nplayer.core.model.SleepSettings) { sleepSettings.value = settings }
    override suspend fun setLibraryTabs(tabs: List<com.audio.nplayer.core.model.LibraryTab>) { libraryTabs.value = tabs }
    override suspend fun setThemeMode(mode: ThemeMode) = Unit
    override suspend fun setTrueBlack(enabled: Boolean) = Unit
    override suspend fun setDynamicColor(enabled: Boolean) = Unit
    override suspend fun setOnboardingCompleted(completed: Boolean) = Unit
    override suspend fun setDefaultSpeed(speed: Float) = Unit
    override suspend fun setLibraryPrefs(prefs: LibraryPrefs) { libraryPrefs.value = prefs }
    override suspend fun addRecentSearch(query: String) { recentSearches.value = (listOf(query) + recentSearches.value).distinct() }
    override suspend fun clearRecentSearches() { recentSearches.value = emptyList() }
}

internal class FakePlayer : PlayerConnection {
    val played = mutableListOf<Pair<Long, Long?>>()
    override val nowPlaying: StateFlow<NowPlaying?> = MutableStateFlow(null)
    override val seekJumps: SharedFlow<SeekJump> = MutableSharedFlow()
    override fun playBook(bookId: Long, startGlobalMs: Long?) { played += bookId to startGlobalMs }
    override fun playPause() = Unit
    override fun playFromSearch(query: String) { played += -1L to null }
    override fun resume() = Unit
    override fun skipBack() = Unit
    override fun skipForward() = Unit
    override fun seekToGlobal(globalMs: Long, recordJump: Boolean) = Unit
    override fun undoJump(jump: SeekJump) = Unit
    override fun skipToNextChapter() = Unit
    override fun skipToPreviousChapter() = Unit
    override fun setSpeed(speed: Float, scope: SpeedScope) = Unit
    override val sleepTimer: StateFlow<com.audio.nplayer.core.model.SleepTimerState> = MutableStateFlow(com.audio.nplayer.core.model.SleepTimerState.Off)
    override fun setSleepTimer(minutes: Int) = Unit
    override fun setSleepTimerEndOfChapter() = Unit
    override fun cancelSleepTimer() = Unit
    override fun extendSleepTimer() = Unit
    override fun restartBook(bookId: Long) = Unit
    override fun setRepeatChapter(enabled: Boolean) = Unit
    override fun addBookmark(note: String?) = Unit
}

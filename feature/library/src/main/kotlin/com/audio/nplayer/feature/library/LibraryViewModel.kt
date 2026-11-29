package com.audio.nplayer.feature.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryActions
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.datastore.SettingsRepository
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.model.BookGroup
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.CollectionSummary
import com.audio.nplayer.core.model.FileListItem
import com.audio.nplayer.core.model.GroupKind
import com.audio.nplayer.core.model.LibraryFilter
import com.audio.nplayer.core.model.LibraryPrefs
import com.audio.nplayer.core.model.LibraryQuery
import com.audio.nplayer.core.model.LibraryRoot
import com.audio.nplayer.core.model.LibrarySort
import com.audio.nplayer.core.model.LibraryTab
import com.audio.nplayer.core.model.LibraryViewMode
import com.audio.nplayer.core.remote.RemoteSync
import com.audio.nplayer.core.scanner.BookFilesManager
import com.audio.nplayer.core.scanner.LibraryRootsManager
import com.audio.nplayer.core.scanner.LibraryScanner
import com.audio.nplayer.core.scanner.ScanState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FolderSection(val root: LibraryRoot, val books: List<BookListItem>)

data class LibraryUiState(
    /** Visible tabs in user order (Settings → Manage tabs, M7). */
    val tabs: List<LibraryTab> = LibraryTab.Default,
    val selectedTab: LibraryTab = LibraryTab.BOOKS,
    /** All visible books (unfiltered); null until the first database emission. */
    val allBooks: List<BookListItem>? = null,
    val prefs: LibraryPrefs = LibraryPrefs(),
    val scan: ScanState = ScanState.Idle,
    val hasRoots: Boolean = false,
    val roots: List<LibraryRoot> = emptyList(),
    val collections: List<CollectionSummary> = emptyList(),
    val files: List<FileListItem> = emptyList(),
    /** Multi-select: selected book ids (empty = not selecting). */
    val selection: Set<Long> = emptySet(),
    /** Loaded book and whether it plays: row play buttons show pause for it. */
    val loadedBookId: Long? = null,
    val loadedIsPlaying: Boolean = false,
    /** "Open app on: Library" users keep Continue listening at the top of Books (Home owns it otherwise). */
    val showContinueListening: Boolean = false,
    /** People tab shows narrators instead of authors. */
    val peopleNarrators: Boolean = false,
    /** Pull to refresh in progress. */
    val refreshing: Boolean = false,
) {
    /** Books tab content: filtered + sorted. */
    val books: List<BookListItem>? get() = allBooks?.let { LibraryQuery.sort(LibraryQuery.filter(it, prefs.filter), prefs.sort) }

    val continueListening: List<BookListItem>
        get() = if (showContinueListening && prefs.filter == LibraryFilter.ALL) allBooks?.let(LibraryQuery::continueListening).orEmpty() else emptyList()

    /** Count shown on the In progress chip. */
    val inProgressCount: Int get() = allBooks.orEmpty().count { it.book.status == BookStatus.IN_PROGRESS }

    /** "3 of 5 finished · 1 in progress" for a series row. */
    fun seriesProgress(name: String): SeriesProgress {
        val books = allBooks.orEmpty().let { LibraryQuery.booksIn(it, GroupKind.SERIES, name) }
        return SeriesProgress(
            total = books.size,
            finished = books.count { it.book.status == BookStatus.FINISHED },
            inProgress = books.count { it.book.status == BookStatus.IN_PROGRESS },
            next = books.firstOrNull { it.book.status == BookStatus.IN_PROGRESS && !it.book.isMissing }
                ?: books.firstOrNull { it.book.status == BookStatus.NOT_STARTED && !it.book.isMissing },
        )
    }

    fun groups(kind: GroupKind): List<BookGroup> = allBooks?.let { LibraryQuery.groups(it, kind) }.orEmpty()

    val folders: List<FolderSection>
        get() = roots.mapNotNull { root ->
            val books = allBooks.orEmpty().filter { it.book.libraryRootId == root.id }
            if (books.isEmpty() && !root.accessLost) null else FolderSection(root, LibraryQuery.sort(books, LibrarySort.TITLE))
        }

    val isSelecting: Boolean get() = selection.isNotEmpty()

    val selectedItems: List<BookListItem> get() = allBooks.orEmpty().filter { it.book.id in selection }

    /** Multi-select "Mark finished" vs "Mark unfinished". */
    val selectionAllFinished: Boolean get() = selectedItems.isNotEmpty() && selectedItems.all { it.book.status == BookStatus.FINISHED }
}

/** Series row summary; [next] is what its play button plays. */
data class SeriesProgress(val total: Int, val finished: Int, val inProgress: Int, val next: BookListItem?)

/** One-off UI events (snackbars). */
sealed interface LibraryEvent {
    data class Deleted(val count: Int, val failed: Int) : LibraryEvent
    data class AddedToCollection(val name: String, val count: Int) : LibraryEvent
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    repository: LibraryRepository,
    private val actions: LibraryActions,
    private val scanner: LibraryScanner,
    private val rootsManager: LibraryRootsManager,
    private val files: BookFilesManager,
    private val settings: SettingsRepository,
    private val player: PlayerConnection,
    /** Pull to refresh also syncs home servers; lazy so tests never build it. */
    private val remoteSync: dagger.Lazy<RemoteSync>,
) : ViewModel() {

    /** Runtime permission for "Scan device storage". */
    val deviceStoragePermission: String get() = rootsManager.deviceStoragePermission
    private val refreshing = MutableStateFlow(false)

    private val selectedTab = MutableStateFlow(
        savedStateHandle.get<String>(KEY_TAB)?.let { name -> LibraryTab.entries.firstOrNull { it.name == name } } ?: LibraryTab.BOOKS,
    )
    private val selection = MutableStateFlow(savedStateHandle.get<LongArray>(KEY_SELECTION)?.toSet().orEmpty())
    val events = MutableStateFlow<LibraryEvent?>(null)

    private val extras = combine(
        player.nowPlaying.map { it?.bookId to (it?.isPlaying == true) }.distinctUntilChanged(),
        settings.displaySettings.map { it.openOnLibrary }.distinctUntilChanged(),
        settings.peopleShowsNarrators,
        refreshing,
        selection,
    ) { loaded, openOnLibrary, narrators, refresh, selected -> Extras(loaded.first, loaded.second, openOnLibrary, narrators, refresh, selected) }

    private val libraryData = combine(repository.books, repository.roots, actions.collections, actions.files, settings.libraryTabs) { books, roots, collections, files, tabs ->
        LibraryData(books, roots, collections, files, tabs)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        selectedTab,
        libraryData,
        scanner.state,
        settings.libraryPrefs,
        extras,
    ) { tab, data, scan, prefs, x ->
        val selected = x.selection
        LibraryUiState(
            tabs = data.tabs,
            // A tab hidden in Settings → Manage tabs falls back to Books.
            selectedTab = tab.takeIf { it in data.tabs } ?: LibraryTab.BOOKS,
            allBooks = data.books,
            prefs = prefs,
            scan = scan,
            hasRoots = data.roots.isNotEmpty(),
            roots = data.roots,
            collections = data.collections,
            files = data.files,
            // Drop ids that disappeared (deleted/hidden elsewhere).
            selection = selected.filterTo(mutableSetOf()) { id -> data.books.any { it.book.id == id } },
            loadedBookId = x.loadedBookId,
            loadedIsPlaying = x.loadedIsPlaying,
            showContinueListening = x.openOnLibrary,
            peopleNarrators = x.narrators,
            refreshing = x.refreshing,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState(selectedTab = selectedTab.value))

    fun selectTab(tab: LibraryTab) {
        savedStateHandle[KEY_TAB] = tab.name
        selectedTab.value = tab
    }

    fun setFilter(filter: LibraryFilter) = updatePrefs { it.copy(filter = filter) }
    fun setSort(sort: LibrarySort) = updatePrefs { it.copy(sort = sort) }
    fun toggleViewMode() = updatePrefs { it.copy(viewMode = if (it.viewMode == LibraryViewMode.LIST) LibraryViewMode.GRID else LibraryViewMode.LIST) }

    private fun updatePrefs(change: (LibraryPrefs) -> LibraryPrefs) {
        viewModelScope.launch { settings.setLibraryPrefs(change(uiState.value.prefs)) }
    }

    fun addFolder(treeUri: String) {
        viewModelScope.launch { rootsManager.addFolder(treeUri) }
    }

    fun rescan() = scanner.requestScan(full = false)

    /** Pull to refresh: rescan folders and sync home servers (N10). */
    fun refresh() {
        scanner.requestScan(full = false)
        runCatching { remoteSync.get().syncNow() }
        viewModelScope.launch {
            refreshing.value = true
            kotlinx.coroutines.delay(REFRESH_INDICATOR_MS)
            refreshing.value = false
        }
    }

    fun onStoragePermission(granted: Boolean) {
        if (granted) viewModelScope.launch { rootsManager.enableDeviceStorage() }
    }

    fun setPeopleNarrators(narrators: Boolean) {
        viewModelScope.launch { settings.setPeopleShowsNarrators(narrators) }
    }

    /** Row play button: pause the loaded book, start a finished one again, otherwise play. */
    fun playOrPause(item: BookListItem) {
        val state = uiState.value
        when {
            item.book.id == state.loadedBookId -> player.playPause()
            item.book.status == BookStatus.FINISHED -> player.restartBook(item.book.id)
            else -> player.playBook(item.book.id)
        }
    }

    fun playBook(bookId: Long) = player.playBook(bookId)
    fun playFile(file: FileListItem) = player.playBook(file.bookId, file.globalStartMs)

    /** Files tab "Shuffle": starts a random file (shuffle only exists here, never inside a book). */
    fun shuffleFiles() {
        uiState.value.files.randomOrNull()?.let(::playFile)
    }

    // ---- Multi-select ----
    fun toggleSelection(bookId: Long) = setSelection(selection.value.let { if (bookId in it) it - bookId else it + bookId })
    fun selectAll() = setSelection(uiState.value.books.orEmpty().map { it.book.id }.toSet())
    fun clearSelection() = setSelection(emptySet())

    private fun setSelection(ids: Set<Long>) {
        selection.value = ids
        savedStateHandle[KEY_SELECTION] = ids.toLongArray()
    }

    fun playSelection() {
        uiState.value.selectedItems.firstOrNull()?.let { playBook(it.book.id) }
        clearSelection()
    }

    fun markSelection(finished: Boolean) = withSelection { ids -> if (finished) actions.markFinished(ids) else actions.markUnfinished(ids) }
    fun hideSelection() = withSelection { ids -> actions.setHidden(ids, true) }

    fun addSelectionTo(collection: CollectionSummary) = withSelection { ids ->
        actions.addToCollection(collection.id, ids)
        events.value = LibraryEvent.AddedToCollection(collection.name, ids.size)
    }

    fun addSelectionToNew(name: String) = withSelection { ids ->
        actions.createCollection(name, ids)
        events.value = LibraryEvent.AddedToCollection(name.trim(), ids.size)
    }

    /** Deletes files from the device (only books whose folder grants write access). */
    fun deleteSelection() = withSelection { ids ->
        val deleted = files.deleteFromDevice(ids)
        actions.removeFromLibrary(deleted)
        events.value = LibraryEvent.Deleted(deleted.size, ids.size - deleted.size)
    }

    fun createCollection(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { actions.createCollection(name) }
    }

    fun consumeEvent() {
        events.value = null
    }

    private fun withSelection(block: suspend (List<Long>) -> Unit) {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        clearSelection()
        viewModelScope.launch { block(ids) }
    }

    private data class Extras(
        val loadedBookId: Long?,
        val loadedIsPlaying: Boolean,
        val openOnLibrary: Boolean,
        val narrators: Boolean,
        val refreshing: Boolean,
        val selection: Set<Long>,
    )

    private data class LibraryData(
        val books: List<BookListItem>,
        val roots: List<LibraryRoot>,
        val collections: List<CollectionSummary>,
        val files: List<FileListItem>,
        val tabs: List<LibraryTab>,
    )

    private companion object {
        const val KEY_TAB = "library_selected_tab"
        const val KEY_SELECTION = "library_selection"
        const val REFRESH_INDICATOR_MS = 1_200L
    }
}

package com.audio.nplayer.feature.library

import androidx.lifecycle.SavedStateHandle
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.FileListItem
import com.audio.nplayer.core.model.LibraryFilter
import com.audio.nplayer.core.model.LibraryPrefs
import com.audio.nplayer.core.model.LibrarySort
import com.audio.nplayer.core.model.LibraryViewMode
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.LibraryTab
import com.audio.nplayer.core.scanner.ScanState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val books = MutableStateFlow<List<BookListItem>>(emptyList())
    private val scanState = MutableStateFlow<ScanState>(ScanState.Idle)
    private val scanner = FakeScanner(scanState)
    private val roots = FakeRootsManager()
    private val actions = FakeActions()
    private val settings = FakeSettings()
    private val player = FakePlayer()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(handle: SavedStateHandle = SavedStateHandle()) = LibraryViewModel(handle, FakeRepository(books), actions, scanner, roots, FakeFiles(deletable = setOf(1)), settings, player, { error("no server sync in unit tests") })

    @Test
    fun `defaults to the Books tab`() = runTest(dispatcher) {
        val vm = vm()
        backgroundScope.launch { vm.uiState.collect {} }
        assertEquals(LibraryTab.BOOKS, vm.uiState.value.selectedTab)
    }

    @Test
    fun `selected tab survives process death via SavedStateHandle`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        vm(handle).selectTab(LibraryTab.SERIES)
        val restored = vm(handle)
        backgroundScope.launch { restored.uiState.collect {} }
        assertEquals(LibraryTab.SERIES, restored.uiState.value.selectedTab)
    }

    @Test
    fun `scan progress and books flow into the UI state`() = runTest(dispatcher) {
        val vm = vm()
        backgroundScope.launch { vm.uiState.collect {} }
        scanState.value = ScanState.Running(booksFound = 3, filesProcessed = 40)
        books.value = listOf(PreviewBooks.first())
        assertEquals(ScanState.Running(3, 40), vm.uiState.value.scan)
        assertEquals(1, vm.uiState.value.books?.size)
    }

    @Test
    fun `adding a folder goes through the roots manager`() = runTest(dispatcher) {
        vm().addFolder("content://tree/x")
        assertEquals(listOf("content://tree/x"), roots.added)
    }

    @Test
    fun `rescan is incremental`() {
        vm().rescan()
        assertTrue(scanner.requests.single() == false)
    }

    @Test
    fun `filter, sort and view mode are remembered in settings`() = runTest(dispatcher) {
        val vm = vm()
        backgroundScope.launch { vm.uiState.collect {} }
        vm.setFilter(LibraryFilter.FINISHED)
        vm.setSort(LibrarySort.TITLE)
        vm.toggleViewMode()
        assertEquals(LibraryPrefs(LibraryFilter.FINISHED, LibrarySort.TITLE, LibraryViewMode.GRID), settings.libraryPrefs.value)
    }

    @Test
    fun `filter applies to the books list`() = runTest(dispatcher) {
        val vm = vm()
        backgroundScope.launch { vm.uiState.collect {} }
        books.value = PreviewBooks
        vm.setFilter(LibraryFilter.FINISHED)
        val finished = PreviewBooks.count { it.book.status == BookStatus.FINISHED }
        assertEquals(finished, vm.uiState.value.books?.size)
    }

    @Test
    fun `selection survives process death and actions clear it`() = runTest(dispatcher) {
        books.value = PreviewBooks
        val handle = SavedStateHandle()
        vm(handle).toggleSelection(PreviewBooks[0].book.id)
        val restored = vm(handle)
        backgroundScope.launch { restored.uiState.collect {} }
        assertEquals(setOf(PreviewBooks[0].book.id), restored.uiState.value.selection)

        restored.markSelection(finished = true)
        assertEquals(listOf("finished:[${PreviewBooks[0].book.id}]"), actions.calls)
        assertTrue(restored.uiState.value.selection.isEmpty())
    }

    @Test
    fun `delete removes only books whose files were deleted`() = runTest(dispatcher) {
        books.value = PreviewBooks
        val vm = vm()
        backgroundScope.launch { vm.uiState.collect {} }
        PreviewBooks.take(2).forEach { vm.toggleSelection(it.book.id) }
        vm.deleteSelection()
        assertEquals(listOf("remove:[1]"), actions.calls)
        assertEquals(LibraryEvent.Deleted(count = 1, failed = 1), vm.events.value)
    }

    @Test
    fun `playing a file starts its book at the file's position`() {
        vm().playFile(FileListItem(9, 4, "Book", "02.mp3", 1_000, 60_000, null))
        assertEquals(listOf(4L to 60_000L), player.played)
    }
}

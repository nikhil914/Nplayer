package com.audio.nplayer.feature.library

import androidx.lifecycle.SavedStateHandle
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.LibraryRoot
import com.audio.nplayer.core.model.LibraryTab
import com.audio.nplayer.core.scanner.LibraryRootsManager
import com.audio.nplayer.core.scanner.LibraryScanner
import com.audio.nplayer.core.scanner.ScanState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(handle: SavedStateHandle = SavedStateHandle()) = LibraryViewModel(handle, FakeRepository(books), scanner, roots)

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
}

private class FakeRepository(override val books: Flow<List<BookListItem>>) : LibraryRepository {
    override val roots: Flow<List<LibraryRoot>> = MutableStateFlow(emptyList())
    override val bookCount: Flow<Int> = MutableStateFlow(0)
    override fun observeBook(id: Long): Flow<com.audio.nplayer.core.model.Book?> = MutableStateFlow(null)
    override fun observeChapters(bookId: Long): Flow<List<com.audio.nplayer.core.model.Chapter>> = MutableStateFlow(emptyList())
    override fun observeBookmarks(bookId: Long): Flow<List<com.audio.nplayer.core.model.Bookmark>> = MutableStateFlow(emptyList())
    override suspend fun updateBookmark(id: Long, title: String?, note: String?) = Unit
    override suspend fun deleteBookmark(id: Long) = Unit
}

private class FakeScanner(override val state: Flow<ScanState>) : LibraryScanner {
    val requests = mutableListOf<Boolean>()
    override fun requestScan(full: Boolean) { requests += full }
}

private class FakeRootsManager : LibraryRootsManager {
    val added = mutableListOf<String>()
    override suspend fun addFolder(treeUri: String): Boolean { added += treeUri; return true }
    override suspend fun enableDeviceStorage() = Unit
    override suspend fun remove(root: LibraryRoot) = Unit
    override val deviceStoragePermission: String = "android.permission.READ_MEDIA_AUDIO"
}

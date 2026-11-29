package com.audio.nplayer.core.database.repository

import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.BookmarkDao
import com.audio.nplayer.core.database.dao.ChapterDao
import com.audio.nplayer.core.database.dao.LibraryRootDao
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.LibraryRoot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Read side of the library for UI. Writes come from the scanner. */
interface LibraryRepository {
    val books: Flow<List<BookListItem>>
    val roots: Flow<List<LibraryRoot>>
    val bookCount: Flow<Int>
    fun observeBook(id: Long): Flow<Book?>
    /** Chapters on the global timeline, in order (embedded chapters, or one per file). */
    fun observeChapters(bookId: Long): Flow<List<Chapter>>
    fun observeBookmarks(bookId: Long): Flow<List<Bookmark>>
    /** Every bookmark across books, newest first. Default empty so test fakes need not implement it. */
    val allBookmarks: Flow<List<Bookmark>> get() = kotlinx.coroutines.flow.flowOf(emptyList())
    suspend fun updateBookmark(id: Long, title: String?, note: String?)
    suspend fun deleteBookmark(id: Long)
    /** Book N+1 of the same series, for "Up next" when a book ends (null without series tags). */
    suspend fun nextInSeries(bookId: Long): Book?
}

@Singleton
internal class RoomLibraryRepository @Inject constructor(
    bookDao: BookDao,
    rootDao: LibraryRootDao,
    private val chapterDao: ChapterDao,
    private val bookmarkDao: BookmarkDao,
) : LibraryRepository {
    override val books: Flow<List<BookListItem>> =
        bookDao.observeBooksWithPosition().map { rows -> rows.map { it.toModel() } }.distinctUntilChanged()

    override val roots: Flow<List<LibraryRoot>> =
        rootDao.observeAll().map { rows -> rows.map { it.toModel() } }.distinctUntilChanged()

    override val bookCount: Flow<Int> = bookDao.observeCount().distinctUntilChanged()

    private val dao = bookDao

    override fun observeBook(id: Long): Flow<Book?> = dao.observeBook(id).map { it?.toModel() }.distinctUntilChanged()

    override fun observeChapters(bookId: Long): Flow<List<Chapter>> =
        chapterDao.observeForBook(bookId).map { rows -> rows.map { it.toModel() } }.distinctUntilChanged()

    override fun observeBookmarks(bookId: Long): Flow<List<Bookmark>> =
        bookmarkDao.observeForBook(bookId).map { rows -> rows.map { it.toModel() } }.distinctUntilChanged()

    override val allBookmarks: Flow<List<Bookmark>> =
        bookmarkDao.observeAll().map { rows -> rows.map { it.toModel() } }.distinctUntilChanged()

    override suspend fun updateBookmark(id: Long, title: String?, note: String?) =
        bookmarkDao.update(id, title?.takeIf { it.isNotBlank() }, note?.takeIf { it.isNotBlank() })

    override suspend fun deleteBookmark(id: Long) = bookmarkDao.delete(id)

    override suspend fun nextInSeries(bookId: Long): Book? = dao.nextInSeries(bookId)?.toModel()
}

package com.audio.nplayer.core.database.repository

import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.LibraryRootDao
import com.audio.nplayer.core.model.BookListItem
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
}

@Singleton
internal class RoomLibraryRepository @Inject constructor(
    bookDao: BookDao,
    rootDao: LibraryRootDao,
) : LibraryRepository {
    override val books: Flow<List<BookListItem>> =
        bookDao.observeBooksWithPosition().map { rows -> rows.map { it.toModel() } }.distinctUntilChanged()

    override val roots: Flow<List<LibraryRoot>> =
        rootDao.observeAll().map { rows -> rows.map { it.toModel() } }.distinctUntilChanged()

    override val bookCount: Flow<Int> = bookDao.observeCount().distinctUntilChanged()
}

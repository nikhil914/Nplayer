package com.audio.nplayer.core.database.repository

import androidx.room.withTransaction
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.CollectionDao
import com.audio.nplayer.core.database.dao.LibraryBrowseDao
import com.audio.nplayer.core.database.dao.PlaybackPositionDao
import com.audio.nplayer.core.database.entity.CollectionEntity
import com.audio.nplayer.core.database.entity.EditedField
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookDetailsEdit
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.ChapterHit
import com.audio.nplayer.core.model.CollectionSummary
import com.audio.nplayer.core.model.FileListItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Library browsing extras and user actions (collections, edits, hide, favourite, status). */
interface LibraryActions {
    val collections: Flow<List<CollectionSummary>>
    val files: Flow<List<FileListItem>>
    val hiddenBooks: Flow<List<Book>>

    fun collectionName(id: Long): Flow<String?>
    fun collectionBookIds(id: Long): Flow<List<Long>>
    suspend fun createCollection(name: String, bookIds: List<Long> = emptyList()): Long
    suspend fun renameCollection(id: Long, name: String)
    suspend fun deleteCollection(id: Long)
    suspend fun addToCollection(id: Long, bookIds: List<Long>)
    suspend fun removeFromCollection(id: Long, bookIds: List<Long>)

    suspend fun searchChapters(query: String, limit: Int = 30): List<ChapterHit>

    suspend fun setFavorite(bookId: Long, favorite: Boolean)
    suspend fun setHidden(bookIds: List<Long>, hidden: Boolean)
    suspend fun markFinished(bookIds: List<Long>)
    suspend fun markUnfinished(bookIds: List<Long>)
    /** The listener's own rating (1–5, null clears it) and note. Defaults do nothing so test fakes need not implement them. */
    suspend fun setRating(bookId: Long, rating: Int?) {}
    suspend fun setReviewNote(bookId: Long, note: String?) {}
    /** Position back to the start, status Not started. */
    suspend fun resetProgress(bookIds: List<Long>)
    suspend fun updateDetails(bookId: Long, edit: BookDetailsEdit)
    /** Removes books from the library (after their files were deleted from the device). */
    suspend fun removeFromLibrary(bookIds: List<Long>)
}

@Singleton
internal class RoomLibraryActions @Inject constructor(
    private val db: ChapterDatabase,
    private val bookDao: BookDao,
    private val collectionDao: CollectionDao,
    private val browseDao: LibraryBrowseDao,
    private val positionDao: PlaybackPositionDao,
) : LibraryActions {

    override val collections: Flow<List<CollectionSummary>> = collectionDao.observeAll()
        .map { rows -> rows.map { CollectionSummary(it.id, it.name, it.bookCount, it.coverUri) } }
        .distinctUntilChanged()

    override val files: Flow<List<FileListItem>> = browseDao.observeFiles()
        .map { rows -> rows.map { FileListItem(it.fileId, it.bookId, it.bookTitle, it.displayName, it.durationMs, it.globalStartMs, it.coverUri) } }
        .distinctUntilChanged()

    override val hiddenBooks: Flow<List<Book>> = bookDao.observeHidden().map { rows -> rows.map { it.toModel() } }

    override fun collectionName(id: Long): Flow<String?> = collectionDao.observe(id).map { it?.name }.distinctUntilChanged()
    override fun collectionBookIds(id: Long): Flow<List<Long>> = collectionDao.observeBookIds(id).distinctUntilChanged()

    override suspend fun createCollection(name: String, bookIds: List<Long>): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        collectionDao.insert(CollectionEntity(name = name.trim(), createdAt = now)).also { id ->
            if (bookIds.isNotEmpty()) collectionDao.addBooks(id, bookIds, now)
        }
    }

    override suspend fun renameCollection(id: Long, name: String) = collectionDao.rename(id, name.trim())
    override suspend fun deleteCollection(id: Long) = collectionDao.delete(id)
    override suspend fun addToCollection(id: Long, bookIds: List<Long>) = collectionDao.addBooks(id, bookIds, System.currentTimeMillis())
    override suspend fun removeFromCollection(id: Long, bookIds: List<Long>) = collectionDao.removeBooks(id, bookIds)

    override suspend fun searchChapters(query: String, limit: Int): List<ChapterHit> =
        if (query.isBlank()) emptyList()
        else browseDao.searchChapters(query.trim(), limit).map { ChapterHit(it.bookId, it.bookTitle, it.title, it.globalStartMs) }

    override suspend fun setFavorite(bookId: Long, favorite: Boolean) = bookDao.setFavorite(bookId, favorite)
    override suspend fun setHidden(bookIds: List<Long>, hidden: Boolean) = bookDao.setHidden(bookIds, hidden)
    override suspend fun markFinished(bookIds: List<Long>) = bookDao.markFinished(bookIds, System.currentTimeMillis())
    override suspend fun markUnfinished(bookIds: List<Long>) = bookDao.markUnfinished(bookIds)

    override suspend fun setRating(bookId: Long, rating: Int?) = bookDao.setRating(bookId, rating?.coerceIn(1, 5))
    override suspend fun setReviewNote(bookId: Long, note: String?) = bookDao.setReviewNote(bookId, note?.trim()?.ifEmpty { null })

    override suspend fun resetProgress(bookIds: List<Long>) = db.withTransaction {
        bookIds.forEach { positionDao.delete(it) }
        bookDao.setStatuses(bookIds, BookStatus.NOT_STARTED.name)
    }

    override suspend fun updateDetails(bookId: Long, edit: BookDetailsEdit) {
        val current = bookDao.getById(bookId) ?: return
        var mask = 0
        if (edit.title != current.title) mask = mask or EditedField.TITLE
        if (edit.author != current.author) mask = mask or EditedField.AUTHOR
        if (edit.narrator != current.narrator) mask = mask or EditedField.NARRATOR
        if (edit.series != current.series || edit.seriesIndex != current.seriesIndex) mask = mask or EditedField.SERIES
        if (edit.coverChanged) mask = mask or EditedField.COVER
        bookDao.updateDetails(
            id = bookId,
            title = edit.title.trim().ifEmpty { current.title },
            author = edit.author?.trim()?.ifEmpty { null },
            narrator = edit.narrator?.trim()?.ifEmpty { null },
            series = edit.series?.trim()?.ifEmpty { null },
            seriesIndex = edit.seriesIndex,
            coverUri = if (edit.coverChanged) edit.coverUri else current.coverUri,
            editedMask = mask,
        )
    }

    override suspend fun removeFromLibrary(bookIds: List<Long>) = bookDao.delete(bookIds)
}

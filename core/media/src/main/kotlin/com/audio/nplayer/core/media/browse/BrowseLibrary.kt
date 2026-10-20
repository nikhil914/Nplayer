package com.audio.nplayer.core.media.browse

import android.content.Context
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaConstants
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.CollectionDao
import com.audio.nplayer.core.database.dao.PlaybackPositionDao
import com.audio.nplayer.core.database.repository.toModel
import com.audio.nplayer.core.media.MediaIds
import com.audio.nplayer.core.media.R
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Builds the [BrowseNode] tree as Media3 items for browsers (Android Auto, system UI) and voice search. */
@OptIn(UnstableApi::class)
class BrowseLibrary @Inject constructor(
    @ApplicationContext private val context: Context,
    private val bookDao: BookDao,
    private val collectionDao: CollectionDao,
    private val positionDao: PlaybackPositionDao,
) {
    /** Root item; its extras ask Auto to show books as a grid and lists elsewhere. */
    fun root(): MediaItem = folder(BrowseNode.Root.id, title = "", extras = contentStyle())

    /** Children of [parentId], or null if the id is unknown. */
    suspend fun children(parentId: String): List<MediaItem>? {
        val node = BrowseNode.parse(parentId) ?: return null
        return when (node) {
            BrowseNode.Root -> BrowseNode.tabs.map(::tab)
            BrowseNode.ContinueListening -> bookItems(BrowseRules.continueListening(books()))
            BrowseNode.Books -> bookItems(BrowseRules.byTitle(books()))
            BrowseNode.Authors -> BrowseRules.authors(books()).map { (name, count) ->
                folder(BrowseNode.Author(name).id, name, subtitle = count(count))
            }
            is BrowseNode.Author -> bookItems(BrowseRules.byAuthor(books(), node.name))
            BrowseNode.Collections -> collectionDao.getAll().map { c ->
                folder(BrowseNode.Collection(c.id).id, c.name, subtitle = count(collectionDao.getBookIds(c.id).size))
            }
            is BrowseNode.Collection -> {
                val byId = books().associateBy { it.id }
                bookItems(collectionDao.getBookIds(node.collectionId).mapNotNull(byId::get))
            }
        }
    }

    /** A browsable node by id (for onGetItem), or null. */
    suspend fun node(id: String): MediaItem? = when (val node = BrowseNode.parse(id)) {
        null -> null
        BrowseNode.Root -> root()
        is BrowseNode.Author -> folder(id, node.name)
        is BrowseNode.Collection -> collectionDao.getAll().firstOrNull { it.id == node.collectionId }?.let { folder(id, it.name) }
        else -> tab(node)
    }

    suspend fun search(query: String): List<MediaItem> = bookItems(BrowseRules.search(books(), query))

    /** Best match for "play <query>"; null when nothing matches. */
    suspend fun bestMatch(query: String): Long? = BrowseRules.search(books(), query).firstOrNull()?.id

    private suspend fun books(): List<Book> = bookDao.getPlayable().map { it.toModel() }

    private suspend fun bookItems(books: List<Book>): List<MediaItem> {
        val positions = positionDao.getAll().associate { it.bookId to it.globalPositionMs }
        return books.map { bookItem(it, positions[it.id] ?: 0) }
    }

    private fun bookItem(book: Book, positionMs: Long): MediaItem {
        val extras = Bundle().apply {
            val (status, fraction) = completion(book, positionMs)
            putInt(MediaConstants.EXTRAS_KEY_COMPLETION_STATUS, status)
            fraction?.let { putDouble(MediaConstants.EXTRAS_KEY_COMPLETION_PERCENTAGE, it) }
        }
        return MediaItem.Builder()
            .setMediaId(MediaIds.book(book.id))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setMediaType(MediaMetadata.MEDIA_TYPE_AUDIO_BOOK)
                    .setTitle(book.title)
                    .setAlbumTitle(book.title)
                    .setArtist(book.author)
                    .setSubtitle(book.author)
                    .setComposer(book.narrator)
                    .setArtworkUri(book.coverUri?.toUri())
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setExtras(extras)
                    .build(),
            )
            .build()
    }

    private fun tab(node: BrowseNode): MediaItem = folder(
        node.id,
        context.getString(
            when (node) {
                BrowseNode.ContinueListening -> R.string.browse_continue
                BrowseNode.Books -> R.string.browse_books
                BrowseNode.Authors -> R.string.browse_authors
                else -> R.string.browse_collections
            },
        ),
    )

    private fun folder(id: String, title: String, subtitle: String? = null, extras: Bundle? = null): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_AUDIO_BOOKS)
                    .apply { extras?.let(::setExtras) }
                    .build(),
            )
            .build()

    private fun count(n: Int) = context.resources.getQuantityString(R.plurals.browse_book_count, n, n)

    private fun contentStyle() = Bundle().apply {
        putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
        putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM)
    }

    companion object {
        /** Auto's "partially played" bar + percentage; finished books show as fully played. */
        fun completion(book: Book, positionMs: Long): Pair<Int, Double?> = when {
            book.status == BookStatus.FINISHED -> MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_FULLY_PLAYED to null
            positionMs > 0 && book.totalDurationMs > 0 ->
                MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_PARTIALLY_PLAYED to (positionMs.toDouble() / book.totalDurationMs).coerceIn(0.0, 1.0)
            else -> MediaConstants.EXTRAS_VALUE_COMPLETION_STATUS_NOT_PLAYED to null
        }
    }
}

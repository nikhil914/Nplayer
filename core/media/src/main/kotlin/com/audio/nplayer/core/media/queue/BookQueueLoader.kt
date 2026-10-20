package com.audio.nplayer.core.media.queue

import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.BookFileDao
import com.audio.nplayer.core.database.dao.ChapterDao
import com.audio.nplayer.core.database.dao.PlaybackPositionDao
import com.audio.nplayer.core.database.entity.BookEntity
import com.audio.nplayer.core.media.MediaExtras
import com.audio.nplayer.core.media.MediaIds
import javax.inject.Inject

/** A book ready to hand to the player: one MediaItem per file (gapless), plus where to start. */
class BookQueue(val bookId: Long, val items: List<MediaItem>, val start: StartPoint)

class BookQueueLoader @Inject constructor(
    private val bookDao: BookDao,
    private val fileDao: BookFileDao,
    private val chapterDao: ChapterDao,
    private val positionDao: PlaybackPositionDao,
) {
    suspend fun load(bookId: Long): BookQueue? {
        val book = bookDao.getById(bookId)?.takeUnless { it.isMissing } ?: return null
        val files = fileDao.getForBook(bookId).ifEmpty { return null }
        // Title shown for a file = its first chapter (file-based chapter, or first embedded one).
        val firstChapterTitle = chapterDao.getForBook(bookId).groupBy { it.fileId }.mapValues { (_, c) -> c.minBy { it.startMsInFile }.title }
        val durations = files.map { it.durationMs }
        val starts = QueuePlan.fileStarts(durations)
        val saved = positionDao.get(bookId)
        val start = QueuePlan.startPoint(files.map { it.id }, durations, saved?.fileId, saved?.positionMs, saved?.globalPositionMs)
        val items = files.mapIndexed { i, f ->
            MediaItem.Builder()
                .setMediaId(MediaIds.file(bookId, f.id))
                .setUri(f.uri)
                .setMimeType(f.mimeType)
                .setMediaMetadata(
                    book.metadataBuilder(MediaMetadata.MEDIA_TYPE_AUDIO_BOOK_CHAPTER)
                        .setTitle(firstChapterTitle[f.id] ?: f.displayName)
                        .setTrackNumber(i + 1)
                        .setTotalTrackCount(files.size)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .setExtras(
                            Bundle().apply {
                                putLong(MediaExtras.BOOK_ID, bookId)
                                putLong(MediaExtras.FILE_ID, f.id)
                                putLong(MediaExtras.FILE_START_MS, starts[i])
                                putLong(MediaExtras.BOOK_DURATION_MS, book.totalDurationMs)
                            },
                        )
                        .build(),
                )
                .build()
        }
        return BookQueue(bookId, items, start)
    }

    suspend fun lastPlayedBookId(): Long? = bookDao.getLastPlayed()?.id

    /** Browsable/playable item representing a whole book (library tree, resumption). */
    fun bookItem(book: BookEntity): MediaItem = MediaItem.Builder()
        .setMediaId(MediaIds.book(book.id))
        .setMediaMetadata(
            book.metadataBuilder(MediaMetadata.MEDIA_TYPE_AUDIO_BOOK)
                .setTitle(book.title)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .build(),
        )
        .build()

    suspend fun playableBooks(): List<MediaItem> = bookDao.getPlayable().map(::bookItem)

    suspend fun bookItem(bookId: Long): MediaItem? = bookDao.getById(bookId)?.let(::bookItem)

    private fun BookEntity.metadataBuilder(type: Int) = MediaMetadata.Builder()
        .setMediaType(type)
        .setAlbumTitle(title)
        .setArtist(author)
        .setAlbumArtist(author)
        .setComposer(narrator)
        .setGenre(genre)
        .setArtworkUri(coverUri?.toUri())
}

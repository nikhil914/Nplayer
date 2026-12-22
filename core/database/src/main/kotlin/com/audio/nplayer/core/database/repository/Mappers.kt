package com.audio.nplayer.core.database.repository

import com.audio.nplayer.core.database.dao.BookWithPosition
import com.audio.nplayer.core.database.entity.BookEntity
import com.audio.nplayer.core.database.entity.BookFileEntity
import com.audio.nplayer.core.database.entity.BookmarkEntity
import com.audio.nplayer.core.database.entity.ChapterEntity
import com.audio.nplayer.core.database.entity.LibraryRootEntity
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookFile
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.LibraryRoot
import com.audio.nplayer.core.model.LibraryRootType

fun BookEntity.toModel() = Book(
    id = id, title = title, author = author, narrator = narrator, series = series, seriesIndex = seriesIndex,
    genre = genre, year = year, description = description, rootUri = rootUri, coverUri = coverUri,
    totalDurationMs = totalDurationMs, addedAt = addedAt, lastPlayedAt = lastPlayedAt,
    status = BookStatus.entries.firstOrNull { it.name == status } ?: BookStatus.NOT_STARTED,
    playbackSpeed = playbackSpeed, isFavorite = isFavorite, isMissing = isMissing, libraryRootId = libraryRootId,
    rating = rating, reviewNote = reviewNote,
)

fun BookWithPosition.toModel() = BookListItem(book = book.toModel(), globalPositionMs = globalPositionMs)

fun BookFileEntity.toModel() = BookFile(
    id = id, bookId = bookId, uri = uri, displayName = displayName, index = index,
    durationMs = durationMs, size = size, lastModified = lastModified, mimeType = mimeType,
)

fun ChapterEntity.toModel() = Chapter(
    id = id, bookId = bookId, fileId = fileId, title = title,
    startMsInFile = startMsInFile, durationMs = durationMs, globalStartMs = globalStartMs,
)

fun LibraryRootEntity.toModel() = LibraryRoot(
    id = id, uri = uri, displayName = displayName,
    type = LibraryRootType.entries.firstOrNull { it.name == type } ?: LibraryRootType.SAF_TREE,
    addedAt = addedAt, accessLost = accessLost,
)

fun BookmarkEntity.toModel() = Bookmark(
    id = id, bookId = bookId, fileId = fileId, positionMs = positionMs, globalPositionMs = globalPositionMs,
    title = title, note = note, createdAt = createdAt,
)

package com.audio.nplayer.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.BookmarkDao
import com.audio.nplayer.core.database.dao.SeekHistoryDao
import com.audio.nplayer.core.database.dao.BookFileDao
import com.audio.nplayer.core.database.dao.ChapterDao
import com.audio.nplayer.core.database.dao.CollectionDao
import com.audio.nplayer.core.database.dao.LibraryBrowseDao
import com.audio.nplayer.core.database.dao.LibraryRootDao
import com.audio.nplayer.core.database.dao.PlaybackPositionDao
import com.audio.nplayer.core.database.entity.BookEntity
import com.audio.nplayer.core.database.entity.BookFileEntity
import com.audio.nplayer.core.database.entity.BookmarkEntity
import com.audio.nplayer.core.database.entity.ChapterEntity
import com.audio.nplayer.core.database.entity.CollectionBookEntity
import com.audio.nplayer.core.database.entity.CollectionEntity
import com.audio.nplayer.core.database.entity.LibraryRootEntity
import com.audio.nplayer.core.database.entity.ListeningSessionEntity
import com.audio.nplayer.core.database.entity.PlaybackPositionEntity
import com.audio.nplayer.core.database.entity.SeekHistoryEntity

/**
 * Schema v1. Every later change bumps the version, adds a Migration in [Migrations] and a
 * MigrationTestHelper test against the exported JSON in core/database/schemas.
 */
@Database(
    version = 1,
    exportSchema = true,
    entities = [
        LibraryRootEntity::class,
        BookEntity::class,
        BookFileEntity::class,
        ChapterEntity::class,
        BookmarkEntity::class,
        PlaybackPositionEntity::class,
        ListeningSessionEntity::class,
        CollectionEntity::class,
        CollectionBookEntity::class,
        SeekHistoryEntity::class,
    ],
)
abstract class ChapterDatabase : RoomDatabase() {
    abstract fun libraryRootDao(): LibraryRootDao
    abstract fun bookDao(): BookDao
    abstract fun bookFileDao(): BookFileDao
    abstract fun chapterDao(): ChapterDao
    abstract fun playbackPositionDao(): PlaybackPositionDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun seekHistoryDao(): SeekHistoryDao
    abstract fun collectionDao(): CollectionDao
    abstract fun libraryBrowseDao(): LibraryBrowseDao
}

/** All migrations, in order. Empty at v1. */
object Migrations {
    val ALL: Array<androidx.room.migration.Migration> = emptyArray()
}

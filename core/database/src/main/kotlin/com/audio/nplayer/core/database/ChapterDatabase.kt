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
import com.audio.nplayer.core.database.dao.ListeningSessionDao
import com.audio.nplayer.core.database.dao.PlaybackPositionDao
import com.audio.nplayer.core.database.dao.TranscriptDao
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
import com.audio.nplayer.core.database.entity.TranscriptSegmentEntity

/**
 * Schema v3 (v2: listening_session.silence_skipped_ms; v3: transcript_segment). Every later change bumps the version, adds a Migration in [Migrations] and a
 * MigrationTestHelper test against the exported JSON in core/database/schemas.
 */
@Database(
    version = 3,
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
        TranscriptSegmentEntity::class,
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
    abstract fun listeningSessionDao(): ListeningSessionDao
    abstract fun transcriptDao(): TranscriptDao
}

/** All migrations, in order. */
object Migrations {
    /** v2: time cut by "Skip silence", recorded per listening session. */
    val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE listening_session ADD COLUMN silence_skipped_ms INTEGER NOT NULL DEFAULT 0")
        }
    }

    /** v3: on-device transcript of a book's audio. */
    val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `transcript_segment` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `book_id` INTEGER NOT NULL, " +
                    "`start_ms` INTEGER NOT NULL, `end_ms` INTEGER NOT NULL, `text` TEXT NOT NULL, " +
                    "FOREIGN KEY(`book_id`) REFERENCES `book`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transcript_segment_book_id_start_ms` ON `transcript_segment` (`book_id`, `start_ms`)")
        }
    }

    val ALL: Array<androidx.room.migration.Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}

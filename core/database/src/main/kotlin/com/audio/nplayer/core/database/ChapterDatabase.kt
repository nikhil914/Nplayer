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
import com.audio.nplayer.core.database.dao.RemoteServerDao
import com.audio.nplayer.core.database.dao.SleepStopDao
import com.audio.nplayer.core.database.dao.TranscriptDao
import com.audio.nplayer.core.database.entity.BookEntity
import com.audio.nplayer.core.database.entity.BookFileEntity
import com.audio.nplayer.core.database.entity.BookFinishEntity
import com.audio.nplayer.core.database.entity.BookmarkEntity
import com.audio.nplayer.core.database.entity.ChapterEntity
import com.audio.nplayer.core.database.entity.CollectionBookEntity
import com.audio.nplayer.core.database.entity.CollectionEntity
import com.audio.nplayer.core.database.entity.LibraryRootEntity
import com.audio.nplayer.core.database.entity.ListeningSessionEntity
import com.audio.nplayer.core.database.entity.PlaybackPositionEntity
import com.audio.nplayer.core.database.entity.SeekHistoryEntity
import com.audio.nplayer.core.database.entity.RemoteServerEntity
import com.audio.nplayer.core.database.entity.SleepStopEntity
import com.audio.nplayer.core.database.entity.TranscriptSegmentEntity

/**
 * Schema v5 (v2: listening_session.silence_skipped_ms; v3: transcript_segment; v4: remote_server;
 * v5: session positions, book_finish, sleep_stop, book.rating and review_note). Every later change bumps the version, adds a Migration in [Migrations] and a
 * MigrationTestHelper test against the exported JSON in core/database/schemas.
 */
@Database(
    version = 5,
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
        RemoteServerEntity::class,
        BookFinishEntity::class,
        SleepStopEntity::class,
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
    abstract fun remoteServerDao(): RemoteServerDao
    abstract fun sleepStopDao(): SleepStopDao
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

    /** v4: signed-in home servers (Jellyfin, Audiobookshelf). */
    val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `remote_server` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `root_id` INTEGER NOT NULL, " +
                    "`type` TEXT NOT NULL, `base_url` TEXT NOT NULL, `server_name` TEXT NOT NULL, `user_id` TEXT NOT NULL, " +
                    "`user_name` TEXT NOT NULL, `token` TEXT NOT NULL, `refresh_token` TEXT, `device_id` TEXT NOT NULL, " +
                    "`last_sync_at` INTEGER NOT NULL, `last_error` TEXT, " +
                    "FOREIGN KEY(`root_id`) REFERENCES `library_root`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_remote_server_root_id` ON `remote_server` (`root_id`)")
            db.execSQL("ALTER TABLE book ADD COLUMN remote_version TEXT")
        }
    }

    /** v5: what "Find my place" and the finish moment need. Nothing is back-filled: older finish dates aren't known. */
    val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE listening_session ADD COLUMN start_position_ms INTEGER")
            db.execSQL("ALTER TABLE listening_session ADD COLUMN end_position_ms INTEGER")
            db.execSQL("ALTER TABLE book ADD COLUMN rating INTEGER")
            db.execSQL("ALTER TABLE book ADD COLUMN review_note TEXT")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `book_finish` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `book_id` INTEGER NOT NULL, " +
                    "`finished_at` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`book_id`) REFERENCES `book`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_book_finish_book_id` ON `book_finish` (`book_id`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `sleep_stop` (`book_id` INTEGER NOT NULL, `timer_start_ms` INTEGER NOT NULL, " +
                    "`last_touch_ms` INTEGER NOT NULL, `stopped_ms` INTEGER NOT NULL, `stopped_at` INTEGER NOT NULL, PRIMARY KEY(`book_id`), " +
                    "FOREIGN KEY(`book_id`) REFERENCES `book`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
        }
    }

    val ALL: Array<androidx.room.migration.Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
}

package com.audio.nplayer.playback

import android.content.Context
import androidx.room.Room
import com.audio.nplayer.core.database.ChapterDatabase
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
import com.audio.nplayer.core.database.di.DatabaseModule
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton

/**
 * Instrumented tests use ONE in-memory database for the whole test process.
 * Hilt creates a new component per test, but PlaybackService (started by an earlier test or by
 * MainActivity's PlayerConnection) outlives it and keeps the component it was created with —
 * a per-component database would leave the service looking at an old, empty one.
 * Tests call [reset] in @Before for isolation.
 */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DatabaseModule::class])
object TestDatabaseModule {
    @Volatile private var shared: ChapterDatabase? = null

    @Provides
    @Singleton
    fun db(@ApplicationContext context: Context): ChapterDatabase =
        shared ?: synchronized(this) {
            shared ?: Room.inMemoryDatabaseBuilder(context, ChapterDatabase::class.java).build().also { shared = it }
        }

    /** Empties every table (call off the main thread). */
    fun reset(db: ChapterDatabase) = db.clearAllTables()

    @Provides fun libraryRootDao(db: ChapterDatabase): LibraryRootDao = db.libraryRootDao()
    @Provides fun bookDao(db: ChapterDatabase): BookDao = db.bookDao()
    @Provides fun bookFileDao(db: ChapterDatabase): BookFileDao = db.bookFileDao()
    @Provides fun chapterDao(db: ChapterDatabase): ChapterDao = db.chapterDao()
    @Provides fun remoteServerDao(db: ChapterDatabase): com.audio.nplayer.core.database.dao.RemoteServerDao = db.remoteServerDao()
    @Provides fun transcriptDao(db: ChapterDatabase): com.audio.nplayer.core.database.dao.TranscriptDao = db.transcriptDao()
    @Provides fun sleepStopDao(db: ChapterDatabase): com.audio.nplayer.core.database.dao.SleepStopDao = db.sleepStopDao()
    @Provides fun playbackPositionDao(db: ChapterDatabase): PlaybackPositionDao = db.playbackPositionDao()
    @Provides fun bookmarkDao(db: ChapterDatabase): BookmarkDao = db.bookmarkDao()
    @Provides fun seekHistoryDao(db: ChapterDatabase): SeekHistoryDao = db.seekHistoryDao()
    @Provides fun collectionDao(db: ChapterDatabase): CollectionDao = db.collectionDao()
    @Provides fun libraryBrowseDao(db: ChapterDatabase): LibraryBrowseDao = db.libraryBrowseDao()
    @Provides fun listeningSessionDao(db: ChapterDatabase): ListeningSessionDao = db.listeningSessionDao()
}

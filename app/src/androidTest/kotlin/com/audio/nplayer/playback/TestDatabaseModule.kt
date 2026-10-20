package com.audio.nplayer.playback

import android.content.Context
import androidx.room.Room
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.database.dao.BookDao
import com.audio.nplayer.core.database.dao.BookmarkDao
import com.audio.nplayer.core.database.dao.SeekHistoryDao
import com.audio.nplayer.core.database.dao.BookFileDao
import com.audio.nplayer.core.database.dao.ChapterDao
import com.audio.nplayer.core.database.dao.LibraryRootDao
import com.audio.nplayer.core.database.dao.PlaybackPositionDao
import com.audio.nplayer.core.database.di.DatabaseModule
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Singleton

/** Instrumented tests use an in-memory database shared by the test and PlaybackService. */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DatabaseModule::class])
object TestDatabaseModule {
    @Provides
    @Singleton
    fun db(@ApplicationContext context: Context): ChapterDatabase =
        Room.inMemoryDatabaseBuilder(context, ChapterDatabase::class.java).build()

    @Provides fun libraryRootDao(db: ChapterDatabase): LibraryRootDao = db.libraryRootDao()
    @Provides fun bookDao(db: ChapterDatabase): BookDao = db.bookDao()
    @Provides fun bookFileDao(db: ChapterDatabase): BookFileDao = db.bookFileDao()
    @Provides fun chapterDao(db: ChapterDatabase): ChapterDao = db.chapterDao()
    @Provides fun playbackPositionDao(db: ChapterDatabase): PlaybackPositionDao = db.playbackPositionDao()
    @Provides fun bookmarkDao(db: ChapterDatabase): BookmarkDao = db.bookmarkDao()
    @Provides fun seekHistoryDao(db: ChapterDatabase): SeekHistoryDao = db.seekHistoryDao()
}

package com.audio.nplayer.core.database.di

import android.content.Context
import androidx.room.Room
import com.audio.nplayer.core.database.ChapterDatabase
import com.audio.nplayer.core.database.DatabaseConstants
import com.audio.nplayer.core.database.Migrations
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
import com.audio.nplayer.core.database.repository.LibraryActions
import com.audio.nplayer.core.database.repository.ListeningHistory
import com.audio.nplayer.core.database.repository.RoomListeningHistory
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.database.repository.RoomLibraryActions
import com.audio.nplayer.core.database.repository.RoomLibraryRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ChapterDatabase =
        Room.databaseBuilder(context, ChapterDatabase::class.java, DatabaseConstants.DATABASE_NAME)
            .addMigrations(*Migrations.ALL)
            .build()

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

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RepositoryModule {
    @Binds
    abstract fun bindLibraryRepository(impl: RoomLibraryRepository): LibraryRepository

    @Binds
    abstract fun bindLibraryActions(impl: RoomLibraryActions): LibraryActions

    @Binds
    abstract fun bindListeningHistory(impl: RoomListeningHistory): ListeningHistory
}

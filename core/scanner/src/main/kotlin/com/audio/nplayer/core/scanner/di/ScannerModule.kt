package com.audio.nplayer.core.scanner.di

import com.audio.nplayer.core.scanner.BookFilesManager
import com.audio.nplayer.core.scanner.DefaultLibraryRootsManager
import com.audio.nplayer.core.scanner.SafBookFilesManager
import com.audio.nplayer.core.scanner.LibraryRootsManager
import com.audio.nplayer.core.scanner.LibraryScanner
import com.audio.nplayer.core.scanner.WorkManagerLibraryScanner
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class ScannerModule {
    @Binds abstract fun bindScanner(impl: WorkManagerLibraryScanner): LibraryScanner
    @Binds abstract fun bindRootsManager(impl: DefaultLibraryRootsManager): LibraryRootsManager
    @Binds abstract fun bindBookFiles(impl: SafBookFilesManager): BookFilesManager
}

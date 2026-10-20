package com.audio.nplayer.core.media.di

import com.audio.nplayer.core.media.NoOpPlayerConnection
import com.audio.nplayer.core.media.PlayerConnection
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class MediaModule {
    @Binds
    abstract fun bindPlayerConnection(impl: NoOpPlayerConnection): PlayerConnection
}

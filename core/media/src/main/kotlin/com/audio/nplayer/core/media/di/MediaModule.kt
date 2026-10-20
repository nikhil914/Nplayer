package com.audio.nplayer.core.media.di

import com.audio.nplayer.core.media.MediaControllerPlayerConnection
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.media.NowPlayingSink
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.multibindings.Multibinds
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class MediaModule {
    @Binds
    abstract fun bindPlayerConnection(impl: MediaControllerPlayerConnection): PlayerConnection

    /** Optional: nothing contributes a sink unless the widget module is present. */
    @Multibinds
    abstract fun nowPlayingSinks(): Set<NowPlayingSink>

    companion object {
        @Provides
        @Singleton
        @ApplicationScope
        fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}

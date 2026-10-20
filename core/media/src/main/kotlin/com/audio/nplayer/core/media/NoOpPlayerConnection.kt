package com.audio.nplayer.core.media

import com.audio.nplayer.core.model.NowPlaying
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** M1 placeholder until the MediaController-backed connection lands in M3. */
@Singleton
internal class NoOpPlayerConnection @Inject constructor() : PlayerConnection {
    override val nowPlaying: StateFlow<NowPlaying?> = MutableStateFlow<NowPlaying?>(null).asStateFlow()
    override fun playPause() = Unit
    override fun seekBy(deltaMs: Long) = Unit
    override fun skipToNextChapter() = Unit
    override fun skipToPreviousChapter() = Unit
}

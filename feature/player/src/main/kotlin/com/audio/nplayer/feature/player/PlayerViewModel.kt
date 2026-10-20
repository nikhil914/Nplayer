package com.audio.nplayer.feature.player

import androidx.lifecycle.ViewModel
import com.audio.nplayer.core.media.PlayerConnection
import com.audio.nplayer.core.model.NowPlaying
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Shared by the mini player and Now Playing. Talks to playback only via [PlayerConnection]. */
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val connection: PlayerConnection,
) : ViewModel() {
    val nowPlaying: StateFlow<NowPlaying?> = connection.nowPlaying

    fun playPause() = connection.playPause()
    fun forward() = connection.seekBy(SKIP_MS)
    fun rewind() = connection.seekBy(-SKIP_MS)
    fun nextChapter() = connection.skipToNextChapter()
    fun previousChapter() = connection.skipToPreviousChapter()

    private companion object {
        const val SKIP_MS = 30_000L
    }
}

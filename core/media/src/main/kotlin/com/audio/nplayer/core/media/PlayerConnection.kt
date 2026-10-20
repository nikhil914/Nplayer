package com.audio.nplayer.core.media

import com.audio.nplayer.core.model.NowPlaying
import kotlinx.coroutines.flow.StateFlow

/**
 * The only door from UI to playback. Backed by a Media3 MediaController in M3;
 * UI never touches ExoPlayer directly.
 */
interface PlayerConnection {
    /** null when nothing has been played yet (mini player hidden). */
    val nowPlaying: StateFlow<NowPlaying?>

    fun playPause()
    fun seekBy(deltaMs: Long)
    fun skipToNextChapter()
    fun skipToPreviousChapter()
}

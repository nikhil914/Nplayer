package com.audio.nplayer.core.media

import com.audio.nplayer.core.model.NowPlaying
import kotlinx.coroutines.flow.StateFlow

/**
 * The only door from UI to playback, backed by a Media3 MediaController.
 * UI never touches ExoPlayer directly.
 */
interface PlayerConnection {
    /** null when nothing is loaded (mini player hidden). Ticks while playing and subscribed. */
    val nowPlaying: StateFlow<NowPlaying?>

    /** Plays [bookId] from its saved position (or keeps playing if it is already loaded). */
    fun playBook(bookId: Long)
    fun playPause()
    fun seekBy(deltaMs: Long)
    fun seekToGlobal(globalMs: Long)
    fun skipToNextChapter()
    /** Restarts the chapter if more than 3 s in, otherwise goes to the previous one. */
    fun skipToPreviousChapter()
}

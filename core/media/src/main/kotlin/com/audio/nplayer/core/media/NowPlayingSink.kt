package com.audio.nplayer.core.media

/** What surfaces outside the app (home-screen widget) need about current playback. */
data class PlaybackSnapshot(
    val bookId: Long,
    val bookTitle: String,
    val author: String?,
    val chapterTitle: String?,
    val coverUri: String?,
    val isPlaying: Boolean,
    /** 0..1 through the whole book. */
    val progress: Float,
    val skipBackSeconds: Int,
    val skipForwardSeconds: Int,
)

/**
 * Receives playback changes from PlaybackService. Modules that sit above core:media (the
 * widget) contribute implementations with `@IntoSet`; the service never depends on them.
 */
interface NowPlayingSink {
    /** null = nothing loaded. Called on play/pause, book/chapter change and periodically while playing. */
    suspend fun onPlayback(snapshot: PlaybackSnapshot?)
}

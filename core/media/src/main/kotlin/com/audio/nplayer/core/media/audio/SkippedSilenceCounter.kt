package com.audio.nplayer.core.media.audio

/**
 * Keeps a monotonic total of skipped audio from a counter that resets to zero now and then
 * (Media3's silence skipper restarts at every flush). Frames are converted at the sample rate
 * current when they were seen, so books with different rates add up correctly.
 */
class SkippedSilenceCounter {
    private var lastFrames = 0L
    private var totalMs = 0.0

    fun update(frames: Long, sampleRate: Int): Long {
        val fresh = if (frames >= lastFrames) frames - lastFrames else frames // a reset happened
        if (sampleRate > 0) totalMs += fresh * 1_000.0 / sampleRate
        lastFrames = frames
        return totalMs.toLong()
    }
}

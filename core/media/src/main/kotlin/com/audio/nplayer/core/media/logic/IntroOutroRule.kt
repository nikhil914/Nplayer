package com.audio.nplayer.core.media.logic

/**
 * Skip intro / outro: the first and last N seconds of each file (publisher jingles).
 * Only automatic movement is affected; a position the user picked is never overridden.
 * Files too short to keep at least [MIN_KEPT_MS] after trimming are left alone.
 */
object IntroOutroRule {
    const val MIN_KEPT_MS = 60_000L
    /** "At the start of a file" = within this much of 0:00 when it begins playing. */
    const val START_SLACK_MS = 1_500L

    fun applies(fileDurationMs: Long, introMs: Long, outroMs: Long): Boolean =
        (introMs > 0 || outroMs > 0) && fileDurationMs > 0 && fileDurationMs - introMs - outroMs >= MIN_KEPT_MS

    /** Where to jump when a file starts playing at [positionMs], or null to stay. */
    fun introTarget(positionMs: Long, fileDurationMs: Long, introMs: Long, outroMs: Long): Long? =
        if (introMs > 0 && positionMs < START_SLACK_MS && applies(fileDurationMs, introMs, outroMs)) introMs else null

    /** True when playback reached the outro of a file that is followed by another file. */
    fun inOutro(positionMs: Long, fileDurationMs: Long, introMs: Long, outroMs: Long, hasNextFile: Boolean): Boolean =
        hasNextFile && outroMs > 0 && applies(fileDurationMs, introMs, outroMs) && positionMs >= fileDurationMs - outroMs
}

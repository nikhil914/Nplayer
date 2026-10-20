package com.audio.nplayer.core.media.logic

import kotlin.math.roundToInt

/** Playback speed: 0.5×–3.0× in 0.05 steps; pitch is kept natural by the player. */
object Speed {
    const val MIN = 0.5f
    const val MAX = 3.0f
    const val STEP = 0.05f
    val PRESETS = listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
    private const val STEPS_PER_UNIT = 20 // 1 / 0.05

    /** Clamp to range and snap to the nearest 0.05. */
    fun normalize(speed: Float): Float {
        val clamped = speed.coerceIn(MIN, MAX)
        return (clamped * STEPS_PER_UNIT).roundToInt() / STEPS_PER_UNIT.toFloat()
    }

    /** Wall-clock time left at the given speed. */
    fun remainingAtSpeed(remainingMs: Long, speed: Float): Long = if (speed <= 0f) remainingMs else (remainingMs / speed).toLong()
}

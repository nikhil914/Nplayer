package com.audio.nplayer.core.media.logic

import kotlin.math.roundToInt

/** Playback speed: 0.5×–3.0× in 0.05 steps; pitch is kept natural by the player. */
object Speed {
    const val MIN = 0.5f
    const val MAX = 3.0f
    const val STEP = 0.05f
    /** Short cycle (notification / Android Auto): 1 → 1.25 → 1.5 → 1.75 → 2 → 1. */
    val PRESETS = listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

    /** The one preset ladder used by steppers everywhere (redesign A4 #16). */
    val LADDER = listOf(0.75f, 1.0f, 1.1f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)

    /** Chips in the Now Playing speed popover. */
    val CHIPS = listOf(1.0f, 1.1f, 1.25f, 1.5f, 1.75f, 2.0f)

    /** Next ladder value above [speed] (or [MAX]). */
    fun stepUp(speed: Float): Float = LADDER.firstOrNull { it > speed + EPSILON } ?: MAX

    /** Next ladder value below [speed] (or [MIN]). */
    fun stepDown(speed: Float): Float = LADDER.lastOrNull { it < speed - EPSILON } ?: MIN

    /** True when [speed] sits on one of the drag "detents" (1, 1.25, 1.5, 1.75, 2). */
    fun isDetent(speed: Float): Boolean = PRESETS.any { kotlin.math.abs(it - speed) < EPSILON }

    private const val EPSILON = 0.001f
    private const val STEPS_PER_UNIT = 20 // 1 / 0.05

    /** Clamp to range and snap to the nearest 0.05. */
    fun normalize(speed: Float): Float {
        val clamped = speed.coerceIn(MIN, MAX)
        return (clamped * STEPS_PER_UNIT).roundToInt() / STEPS_PER_UNIT.toFloat()
    }

    /** Wall-clock time left at the given speed. */
    fun remainingAtSpeed(remainingMs: Long, speed: Float): Long = if (speed <= 0f) remainingMs else (remainingMs / speed).toLong()
}

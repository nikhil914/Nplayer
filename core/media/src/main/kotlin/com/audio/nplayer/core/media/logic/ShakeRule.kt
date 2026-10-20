package com.audio.nplayer.core.media.logic

import kotlin.math.sqrt

/** A deliberate shake: acceleration well above gravity, debounced so one shake counts once. */
class ShakeRule(private val thresholdG: Float = 2.6f, private val debounceMs: Long = 1_500) {
    private var lastShakeAt = Long.MIN_VALUE / 2

    /** [x], [y], [z] in m/s² (accelerometer, gravity included); returns true for a new shake. */
    fun onSample(x: Float, y: Float, z: Float, nowMs: Long): Boolean {
        val g = sqrt(x * x + y * y + z * z) / GRAVITY
        if (g < thresholdG || nowMs - lastShakeAt < debounceMs) return false
        lastShakeAt = nowMs
        return true
    }

    private companion object {
        const val GRAVITY = 9.80665f
    }
}

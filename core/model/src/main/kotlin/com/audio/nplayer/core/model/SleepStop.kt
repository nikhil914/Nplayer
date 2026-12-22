package com.audio.nplayer.core.model

import kotlin.math.abs

/** Where the sleep timer stopped a book, and the last places the listener was surely awake. */
data class SleepStop(
    val bookId: Long,
    /** Book position when the timer was set. */
    val timerStartMs: Long,
    /** Book position when the phone was last touched or shaken. */
    val lastTouchMs: Long,
    val stoppedMs: Long,
    val stoppedAt: Long,
) {
    enum class Place { LAST_TOUCH, TIMER_START }

    data class Offer(val place: Place, val positionMs: Long)

    /** Places worth going back to: well before the stop, and not two names for the same spot. */
    val offers: List<Offer>
        get() = listOf(Offer(Place.LAST_TOUCH, lastTouchMs), Offer(Place.TIMER_START, timerStartMs))
            .filter { stoppedMs - it.positionMs >= MIN_BACK_MS }
            .fold(emptyList()) { kept, offer ->
                if (kept.any { abs(it.positionMs - offer.positionMs) < SAME_SPOT_MS }) kept else kept + offer
            }

    /** Not right away (the listener may only be pausing), and not days later. */
    fun isOfferedAt(nowMs: Long): Boolean = offers.isNotEmpty() && nowMs - stoppedAt in OFFER_AFTER_MS..OFFER_UNTIL_MS

    companion object {
        const val MIN_BACK_MS = 60_000L
        const val SAME_SPOT_MS = 30_000L
        const val OFFER_AFTER_MS = 10 * 60_000L
        const val OFFER_UNTIL_MS = 3 * 24 * 60 * 60_000L
    }
}

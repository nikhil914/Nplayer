package com.audio.nplayer.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Haptic tokens (redesign spec, Appendix 3 §10.4). Feature code calls these instead of
 * [HapticFeedback] directly, so one setting can turn every haptic off.
 * Haptics still fire with reduced motion: they are not motion.
 */
@Immutable
class ChapterHaptics internal constructor(
    private val feedback: HapticFeedback?,
    val enabled: Boolean,
) {
    private fun perform(type: HapticFeedbackType) {
        if (enabled) feedback?.performHapticFeedback(type)
    }

    /** Play pressed. */
    fun play() = perform(HapticFeedbackType.ToggleOn)
    /** Pause pressed. */
    fun pause() = perform(HapticFeedbackType.ToggleOff)
    /** Skip ± N s, chapter next / previous. */
    fun skip() = perform(HapticFeedbackType.ContextClick)
    /** Bookmark added, sleep timer extended by shaking. */
    fun confirm() = perform(HapticFeedbackType.Confirm)
    /** Cancel on a destructive confirmation (the confirm itself is not celebrated). */
    fun reject() = perform(HapticFeedbackType.Reject)
    /** Seek drag crosses a chapter; speed slider lands on a preset. */
    fun segmentTick() = perform(HapticFeedbackType.SegmentTick)
    /** Speed slider step (every 0.05×). */
    fun frequentTick() = perform(HapticFeedbackType.SegmentFrequentTick)
    /** Seek drag passes the original position again. */
    fun threshold() = perform(HapticFeedbackType.GestureThresholdActivate)
    /** Long-press actions (bookmark with note, selection). */
    fun longPress() = perform(HapticFeedbackType.LongPress)

    companion object {
        /** No-op instance, for previews and tests outside [ChapterTheme]. */
        val None = ChapterHaptics(feedback = null, enabled = false)
    }
}

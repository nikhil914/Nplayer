package com.audio.nplayer.ui.adaptive

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.window.core.layout.WindowSizeClass

/**
 * List–detail only on genuinely large windows: expanded width (≥ 840 dp) AND at least medium
 * height (≥ 480 dp). Every phone stays single-pane — portrait is < 600 dp wide, and a landscape
 * phone (even ≥ 840 dp wide) is < 480 dp tall. Unfolded foldables (~ 673 dp) also stay single-pane.
 */
object TwoPanePolicy {
    const val MIN_WIDTH_DP = WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND
    const val MIN_HEIGHT_DP = WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND

    fun useTwoPane(widthDp: Float, heightDp: Float): Boolean = widthDp >= MIN_WIDTH_DP && heightDp >= MIN_HEIGHT_DP
}

@Composable
fun rememberUseTwoPane(): Boolean {
    val size = currentWindowAdaptiveInfo().windowSizeClass
    return size.isWidthAtLeastBreakpoint(TwoPanePolicy.MIN_WIDTH_DP) && size.isHeightAtLeastBreakpoint(TwoPanePolicy.MIN_HEIGHT_DP)
}

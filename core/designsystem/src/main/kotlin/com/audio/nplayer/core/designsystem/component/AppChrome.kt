package com.audio.nplayer.core.designsystem.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter

/**
 * Shared state of the app's bottom chrome (bottom bar + mini player, redesign A5.1).
 *
 * Screens never draw the bar themselves; they ask for it to step aside ([HideBottomBar],
 * [HideMiniPlayer]), read how much room it takes ([bottomContentPadding]) and listen for a re-tap
 * of their tab ([OnTabReselected]). The shell owns one instance and provides it with [LocalAppChrome].
 */
@Stable
class AppChromeState(
    /** false for the throwaway default used by screen tests and previews. */
    val fromShell: Boolean = false,
) {
    private val barRequests = mutableStateMapOf<Any, Unit>()
    private val miniRequests = mutableStateMapOf<Any, Unit>()
    private val reselects = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /** Some screen (selection mode, Edit details) wants the bar out of the way. */
    val isBarHidden: Boolean get() = barRequests.isNotEmpty()

    /** Some screen (Home hero showing the loaded book) wants the mini player out of the way. */
    val isMiniPlayerHidden: Boolean get() = miniRequests.isNotEmpty()

    /** Height of the chrome above the system bottom inset: bar and floating mini player with gaps. */
    var bottomChromeHeight: Dp by mutableStateOf(0.dp)

    /** Width taken at the start edge by the navigation rail (0 with the bottom bar). */
    var startChromeWidth: Dp by mutableStateOf(0.dp)

    /** Opens Now Playing over the current screen (set by the player host). */
    var openNowPlaying: () -> Unit = {}

    val tabReselects: SharedFlow<String> get() = reselects.asSharedFlow()

    /** Tab the user just tapped in the bar (not reached by back); consumed once by that tab's root. */
    private var tappedTab: String? by mutableStateOf(null)

    fun notifyTabTapped(tab: String) {
        tappedTab = tab
    }

    /** true once after the user tapped [tab] in the bar, e.g. Search raises the keyboard then. */
    fun consumeTabTap(tab: String): Boolean {
        if (tappedTab != tab) return false
        tappedTab = null
        return true
    }

    fun requestHideBar(key: Any, hide: Boolean) {
        if (hide) barRequests[key] = Unit else barRequests.remove(key)
    }

    fun requestHideMiniPlayer(key: Any, hide: Boolean) {
        if (hide) miniRequests[key] = Unit else miniRequests.remove(key)
    }

    fun notifyTabReselected(tab: String) {
        reselects.tryEmit(tab)
    }
}

/** The shell's chrome; a throwaway instance when nothing provides one (tests, previews). */
val LocalAppChrome = staticCompositionLocalOf { AppChromeState() }

/**
 * Chrome height used when no shell provides one (screen tests, previews): room for a floating
 * mini player, as before the bottom bar existed.
 */
val LocalDefaultBottomChrome = compositionLocalOf { 80.dp }

/** Hides the bottom bar while this is composed and [hidden] is true. */
@Composable
fun HideBottomBar(hidden: Boolean = true) {
    val chrome = LocalAppChrome.current
    val key = remember { Any() }
    DisposableEffect(chrome, hidden) {
        chrome.requestHideBar(key, hidden)
        onDispose { chrome.requestHideBar(key, false) }
    }
}

/** Hides the mini player while this is composed and [hidden] is true. */
@Composable
fun HideMiniPlayer(hidden: Boolean = true) {
    val chrome = LocalAppChrome.current
    val key = remember { Any() }
    DisposableEffect(chrome, hidden) {
        chrome.requestHideMiniPlayer(key, hidden)
        onDispose { chrome.requestHideMiniPlayer(key, false) }
    }
}

/** Runs [action] when the user taps the already-selected [tab] in the bottom bar or rail. */
@Composable
fun OnTabReselected(tab: String, action: suspend () -> Unit) {
    val chrome = LocalAppChrome.current
    val current by rememberUpdatedState(action)
    LaunchedEffect(chrome, tab) {
        chrome.tabReselects.filter { it == tab }.collect { current() }
    }
}

/**
 * Bottom padding for scrolling content so the last row clears the system inset, the bar and the
 * mini player (redesign A5.1 `listBottomPadding`).
 */
@Composable
fun bottomContentPadding(extra: Dp = 16.dp): Dp {
    val inset = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
    return inset + chromeHeight() + extra
}

/** Chrome height without the system inset (for snackbars and docked fields). */
@Composable
fun chromeHeight(): Dp {
    val chrome = LocalAppChrome.current
    return if (chrome.fromShell) chrome.bottomChromeHeight else LocalDefaultBottomChrome.current
}

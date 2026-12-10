package com.audio.nplayer.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.audio.nplayer.R
import com.audio.nplayer.core.designsystem.component.AppChromeState
import com.audio.nplayer.core.designsystem.component.HideMiniPlayer
import com.audio.nplayer.core.designsystem.component.LocalAppChrome
import com.audio.nplayer.core.designsystem.component.chromeHeight
import com.audio.nplayer.core.designsystem.theme.ChapterMotion
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.feature.book.navigation.EditBookDestination
import com.audio.nplayer.feature.book.navigation.navigateToBook
import com.audio.nplayer.feature.library.navigation.OnboardingDestination
import com.audio.nplayer.feature.player.PlayerHost
import com.audio.nplayer.navigation.ChapterNavHost
import com.audio.nplayer.navigation.HomeGraph
import com.audio.nplayer.navigation.TopTab
import com.audio.nplayer.navigation.navigateToTab
import com.audio.nplayer.navigation.popToTabRoot

/**
 * App shell (redesign Phase 3): the four-tab bottom bar (rail on wide or short windows) around one
 * NavHost whose tabs are nested graphs with saved back stacks, the persistent mini player floating
 * above the bar, and Now Playing as an overlay on top of everything.
 */
@Composable
fun ChapterApp(
    onboardingCompleted: Boolean,
    openOnLibrary: Boolean = false,
    youNeedsAttention: Boolean = false,
    updateReady: Boolean = false,
    onInstallUpdate: () -> Unit = {},
) {
    val navController = rememberNavController()
    // Start destination is fixed for the lifetime of this composition (avoids graph rebuilds).
    val startDestination: Any = remember { if (onboardingCompleted) HomeGraph else OnboardingDestination }
    val chrome = remember { AppChromeState(fromShell = true) }
    val entry by navController.currentBackStackEntryAsState()
    val destination = entry?.destination
    var selectedTab by rememberSaveable { mutableStateOf(TopTab.HOME) }
    // Pushed screens shared by every tab (Book detail, Settings…) keep the tab they were opened from.
    LaunchedEffect(destination) { TopTab.entries.firstOrNull { it.contains(destination) }?.let { selectedTab = it } }

    // "Open app on: Library" — only on a cold start, so back from Library still lands on Home.
    var startedOnLibrary by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (openOnLibrary && onboardingCompleted && !startedOnLibrary) {
            startedOnLibrary = true
            navController.navigateToTab(TopTab.LIBRARY)
        }
    }

    val haptics = ChapterTheme.haptics
    val onSelect: (TopTab) -> Unit = { tab ->
        if (tab == selectedTab) {
            // Re-tap: first back to the tab's root, then scroll to top / focus (N9).
            if (!navController.popToTabRoot(tab)) chrome.notifyTabReselected(tab.name)
        } else {
            haptics.skip()
            chrome.notifyTabTapped(tab.name)
            selectedTab = tab
            navController.navigateToTab(tab)
        }
    }

    val showChrome = destination != null && !destination.isFullScreen()
    val useRail = rememberUseRail()
    val barVisible = showChrome && !useRail && !chrome.isBarHidden
    val defaultBarHeight = ChapterTheme.spacing.bottomBarHeight
    var barHeight by remember { mutableStateOf(defaultBarHeight) }

    CompositionLocalProvider(LocalAppChrome provides chrome) {
        HideMiniPlayer(!showChrome)
        PlayerHost(
            onOpenBook = navController::navigateToBook,
            bottomBarHeight = if (barVisible) barHeight else 0.dp,
            startInset = if (showChrome && useRail) ChapterTheme.spacing.railWidth else 0.dp,
            modifier = Modifier.fillMaxSize().background(ChapterTheme.colors.background),
        ) {
            Row(Modifier.fillMaxSize()) {
                if (showChrome && useRail) {
                    ChapterNavigationRail(selected = selectedTab, onSelect = onSelect, youNeedsAttention = youNeedsAttention)
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    ChapterNavHost(
                        navController = navController,
                        startDestination = startDestination,
                        onSelectTab = { tab -> if (tab != selectedTab) onSelect(tab) },
                    )
                }
            }
            AnimatedVisibility(
                visible = barVisible,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(ChapterMotion.MEDIUM, easing = ChapterMotion.EmphasizedDecelerate)) { it },
                exit = slideOutVertically(tween(ChapterMotion.MEDIUM, easing = ChapterMotion.EmphasizedAccelerate)) { it },
            ) {
                ChapterBottomBar(
                    selected = selectedTab,
                    onSelect = onSelect,
                    youNeedsAttention = youNeedsAttention,
                    onHeight = { barHeight = it },
                )
            }
            UpdateReadySnackbar(
                visible = updateReady,
                onRestart = onInstallUpdate,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = if (showChrome && useRail) ChapterTheme.spacing.railWidth else 0.dp, bottom = chromeHeight() + 8.dp),
            )
        }
    }
}

/** A downloaded Play update waits for the user: restarting installs it. */
@Composable
private fun UpdateReadySnackbar(visible: Boolean, onRestart: () -> Unit, modifier: Modifier = Modifier) {
    val host = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val restart by rememberUpdatedState(onRestart)
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        val result = host.showSnackbar(
            message = resources.getString(R.string.update_downloaded),
            actionLabel = resources.getString(R.string.update_restart),
            duration = SnackbarDuration.Indefinite,
        )
        if (result == SnackbarResult.ActionPerformed) restart()
    }
    SnackbarHost(hostState = host, modifier = modifier)
}

/** Screens that cover the chrome: onboarding and Edit details (focused editing). */
private fun NavDestination.isFullScreen(): Boolean =
    hasRoute(OnboardingDestination::class) || hasRoute(EditBookDestination::class)

/** Rail instead of the bottom bar on windows ≥ 600 dp wide or < 480 dp tall (N1). */
@Composable
internal fun rememberUseRail(): Boolean {
    val size = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    return with(density) { NavigationPolicy.useRail(size.width.toDp().value, size.height.toDp().value) }
}

object NavigationPolicy {
    const val RAIL_MIN_WIDTH_DP = 600f
    const val RAIL_MAX_HEIGHT_DP = 480f

    fun useRail(widthDp: Float, heightDp: Float): Boolean = widthDp >= RAIL_MIN_WIDTH_DP || heightDp < RAIL_MAX_HEIGHT_DP
}

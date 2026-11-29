package com.audio.nplayer.navigation

import androidx.annotation.StringRes
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.audio.nplayer.R
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.feature.home.navigation.HomeDestination
import com.audio.nplayer.feature.library.navigation.LibraryDestination
import com.audio.nplayer.feature.library.navigation.SearchDestination
import com.audio.nplayer.feature.settings.navigation.YouDestination
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

@Serializable data object HomeGraph
@Serializable data object LibraryGraph
@Serializable data object SearchGraph
@Serializable data object YouGraph

/**
 * The four destinations of the bottom bar / rail (redesign N1). Each is a nested graph so its
 * back stack is saved and restored when the user switches tabs (N9).
 */
enum class TopTab(
    val graph: Any,
    val graphClass: KClass<*>,
    val root: Any,
    val rootClass: KClass<*>,
    @param:StringRes val labelRes: Int,
    val icon: ChapterIcon,
    val selectedIcon: ChapterIcon,
) {
    HOME(HomeGraph, HomeGraph::class, HomeDestination, HomeDestination::class, R.string.tab_home, ChapterIcons.Home, ChapterIcons.HomeFilled),
    LIBRARY(LibraryGraph, LibraryGraph::class, LibraryDestination, LibraryDestination::class, R.string.tab_library, ChapterIcons.LibraryBooks, ChapterIcons.LibraryBooksFilled),
    SEARCH(SearchGraph, SearchGraph::class, SearchDestination, SearchDestination::class, R.string.tab_search, ChapterIcons.Search, ChapterIcons.Search),
    YOU(YouGraph, YouGraph::class, YouDestination, YouDestination::class, R.string.tab_you, ChapterIcons.Person, ChapterIcons.PersonFilled),
    ;

    fun contains(destination: NavDestination?): Boolean = destination?.hierarchy?.any { it.hasRoute(graphClass) } == true

    fun isRoot(destination: NavDestination?): Boolean = destination?.hasRoute(rootClass) == true
}

/** Switches tab: saves the current tab's stack, restores the target's (N9). */
fun NavController.navigateToTab(tab: TopTab) {
    navigate(tab.graph) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** First re-tap of the selected tab: back to its root. Returns false when already there. */
fun NavController.popToTabRoot(tab: TopTab): Boolean {
    if (tab.isRoot(currentDestination)) return false
    return popBackStack(tab.root, inclusive = false)
}

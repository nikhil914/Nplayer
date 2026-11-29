package com.audio.nplayer.feature.settings.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.audio.nplayer.feature.settings.SettingsNavigation
import com.audio.nplayer.feature.settings.SettingsRoute
import com.audio.nplayer.feature.settings.licences.LicencesRoute
import com.audio.nplayer.feature.settings.stats.StatsRoute
import com.audio.nplayer.feature.settings.tabs.ManageTabsRoute
import com.audio.nplayer.feature.settings.folders.LibraryFoldersRoute
import com.audio.nplayer.feature.settings.hidden.HiddenBooksRoute
import kotlinx.serialization.Serializable

@Serializable data object SettingsDestination
@Serializable data object LibraryFoldersDestination
@Serializable data object HiddenBooksDestination
@Serializable data object ManageTabsDestination
@Serializable data object LicencesDestination
@Serializable data object StatsDestination

fun NavController.navigateToSettings(navOptions: NavOptions? = null) = navigate(SettingsDestination, navOptions)
fun NavController.navigateToLibraryFolders(navOptions: NavOptions? = null) = navigate(LibraryFoldersDestination, navOptions)

fun NavController.navigateToHiddenBooks(navOptions: NavOptions? = null) = navigate(HiddenBooksDestination, navOptions)

fun NavController.navigateToManageTabs(navOptions: NavOptions? = null) = navigate(ManageTabsDestination, navOptions)

fun NavGraphBuilder.settingsScreen(navigation: SettingsNavigation) {
    composable<SettingsDestination> { SettingsRoute(navigation) }
}

fun NavController.navigateToLicences(navOptions: NavOptions? = null) = navigate(LicencesDestination, navOptions)

fun NavController.navigateToStats(navOptions: NavOptions? = null) = navigate(StatsDestination, navOptions)

fun NavGraphBuilder.statsScreen(onBack: () -> Unit) {
    composable<StatsDestination> { StatsRoute(onBack = onBack) }
}

fun NavGraphBuilder.licencesScreen(onBack: () -> Unit) {
    composable<LicencesDestination> { LicencesRoute(onBack = onBack) }
}

fun NavGraphBuilder.manageTabsScreen(onBack: () -> Unit) {
    composable<ManageTabsDestination> { ManageTabsRoute(onBack = onBack) }
}

fun NavGraphBuilder.hiddenBooksScreen(onBack: () -> Unit) {
    composable<HiddenBooksDestination> { HiddenBooksRoute(onBack = onBack) }
}

fun NavGraphBuilder.libraryFoldersScreen(onBack: () -> Unit) {
    composable<LibraryFoldersDestination> { LibraryFoldersRoute(onBack = onBack) }
}

// --- You tab (redesign Phase 3) ---

@Serializable data object YouDestination
@Serializable data object BookmarksDestination
@Serializable data class HomeServersDestination(val add: Boolean = false)

/** Where the You tab's rows lead; `:app` wires these to the pushed screens. */
class YouNavigation(
    val onOpenBookmarks: () -> Unit,
    val onOpenStats: () -> Unit,
    val onOpenHiddenBooks: () -> Unit,
    val onOpenSettings: () -> Unit,
)

fun NavGraphBuilder.youScreen(navigation: YouNavigation) {
    composable<YouDestination> { com.audio.nplayer.feature.settings.you.YouRoute(navigation) }
}

fun NavController.navigateToBookmarks(navOptions: NavOptions? = null) = navigate(BookmarksDestination, navOptions)

fun NavController.navigateToHomeServers(add: Boolean = false, navOptions: NavOptions? = null) =
    navigate(HomeServersDestination(add), navOptions)

fun NavGraphBuilder.bookmarksScreen(onBack: () -> Unit, onOpenBook: (Long) -> Unit) {
    composable<BookmarksDestination> {
        com.audio.nplayer.feature.settings.bookmarks.BookmarksRoute(onBack = onBack, onOpenBook = onOpenBook)
    }
}

fun NavGraphBuilder.homeServersScreen(onBack: () -> Unit) {
    composable<HomeServersDestination> { entry ->
        val add = entry.toRoute<HomeServersDestination>().add
        com.audio.nplayer.feature.settings.servers.HomeServersRoute(add = add, onBack = onBack)
    }
}

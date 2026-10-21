package com.audio.nplayer.feature.settings.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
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

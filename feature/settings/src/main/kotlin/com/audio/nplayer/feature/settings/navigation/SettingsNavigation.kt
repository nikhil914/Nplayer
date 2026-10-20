package com.audio.nplayer.feature.settings.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import com.audio.nplayer.feature.settings.SettingsRoute
import com.audio.nplayer.feature.settings.folders.LibraryFoldersRoute
import kotlinx.serialization.Serializable

@Serializable data object SettingsDestination
@Serializable data object LibraryFoldersDestination

fun NavController.navigateToSettings(navOptions: NavOptions? = null) = navigate(SettingsDestination, navOptions)
fun NavController.navigateToLibraryFolders(navOptions: NavOptions? = null) = navigate(LibraryFoldersDestination, navOptions)

fun NavGraphBuilder.settingsScreen(onBack: () -> Unit, onOpenLibraryFolders: () -> Unit) {
    composable<SettingsDestination> { SettingsRoute(onBack = onBack, onOpenLibraryFolders = onOpenLibraryFolders) }
}

fun NavGraphBuilder.libraryFoldersScreen(onBack: () -> Unit) {
    composable<LibraryFoldersDestination> { LibraryFoldersRoute(onBack = onBack) }
}

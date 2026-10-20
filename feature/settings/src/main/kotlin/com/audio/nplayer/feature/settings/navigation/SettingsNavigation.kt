package com.audio.nplayer.feature.settings.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import com.audio.nplayer.feature.settings.SettingsRoute
import com.audio.nplayer.feature.settings.folders.LibraryFoldersRoute
import com.audio.nplayer.feature.settings.hidden.HiddenBooksRoute
import kotlinx.serialization.Serializable

@Serializable data object SettingsDestination
@Serializable data object LibraryFoldersDestination
@Serializable data object HiddenBooksDestination

fun NavController.navigateToSettings(navOptions: NavOptions? = null) = navigate(SettingsDestination, navOptions)
fun NavController.navigateToLibraryFolders(navOptions: NavOptions? = null) = navigate(LibraryFoldersDestination, navOptions)

fun NavController.navigateToHiddenBooks(navOptions: NavOptions? = null) = navigate(HiddenBooksDestination, navOptions)

fun NavGraphBuilder.settingsScreen(onBack: () -> Unit, onOpenLibraryFolders: () -> Unit, onOpenHiddenBooks: () -> Unit) {
    composable<SettingsDestination> { SettingsRoute(onBack = onBack, onOpenLibraryFolders = onOpenLibraryFolders, onOpenHiddenBooks = onOpenHiddenBooks) }
}

fun NavGraphBuilder.hiddenBooksScreen(onBack: () -> Unit) {
    composable<HiddenBooksDestination> { HiddenBooksRoute(onBack = onBack) }
}

fun NavGraphBuilder.libraryFoldersScreen(onBack: () -> Unit) {
    composable<LibraryFoldersDestination> { LibraryFoldersRoute(onBack = onBack) }
}

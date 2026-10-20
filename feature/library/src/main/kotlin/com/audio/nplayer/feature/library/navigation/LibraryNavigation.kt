package com.audio.nplayer.feature.library.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import com.audio.nplayer.feature.library.LibraryRoute
import com.audio.nplayer.feature.library.onboarding.OnboardingRoute
import com.audio.nplayer.feature.library.search.SearchRoute
import kotlinx.serialization.Serializable

@Serializable data object LibraryDestination
@Serializable data object SearchDestination
@Serializable data object OnboardingDestination

fun NavController.navigateToSearch(navOptions: NavOptions? = null) = navigate(SearchDestination, navOptions)
fun NavController.navigateToOnboarding(navOptions: NavOptions? = null) = navigate(OnboardingDestination, navOptions)

fun NavGraphBuilder.libraryScreen(
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onAddFolder: () -> Unit,
) {
    composable<LibraryDestination> {
        LibraryRoute(
            onOpenSearch = onOpenSearch,
            onOpenSettings = onOpenSettings,
            onOpenBook = onOpenBook,
            onAddFolder = onAddFolder,
        )
    }
}

fun NavGraphBuilder.searchScreen(onBack: () -> Unit) {
    composable<SearchDestination> { SearchRoute(onBack = onBack) }
}

fun NavGraphBuilder.onboardingScreen(onFinished: () -> Unit) {
    composable<OnboardingDestination> { OnboardingRoute(onFinished = onFinished) }
}

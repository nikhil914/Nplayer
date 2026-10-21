package com.audio.nplayer.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.navOptions
import com.audio.nplayer.core.designsystem.theme.ChapterMotion
import com.audio.nplayer.feature.book.navigation.bookScreen
import com.audio.nplayer.feature.book.navigation.editBookScreen
import com.audio.nplayer.feature.book.navigation.navigateToBook
import com.audio.nplayer.feature.book.navigation.navigateToEditBook
import com.audio.nplayer.feature.book.BookDetailNavigation
import com.audio.nplayer.feature.book.BookDetailRoute
import com.audio.nplayer.feature.library.LibraryNavigation
import com.audio.nplayer.feature.library.LibraryTwoPane
import com.audio.nplayer.ui.adaptive.rememberUseTwoPane
import com.audio.nplayer.feature.library.navigation.LibraryDestination
import com.audio.nplayer.feature.library.navigation.bookListScreen
import com.audio.nplayer.feature.library.navigation.navigateToCollection
import com.audio.nplayer.feature.library.navigation.navigateToGroup
import com.audio.nplayer.feature.library.navigation.OnboardingDestination
import com.audio.nplayer.feature.library.navigation.libraryScreen
import com.audio.nplayer.feature.library.navigation.navigateToSearch
import com.audio.nplayer.feature.library.navigation.onboardingScreen
import com.audio.nplayer.feature.library.navigation.searchScreen
import com.audio.nplayer.feature.settings.SettingsNavigation
import com.audio.nplayer.feature.settings.navigation.hiddenBooksScreen
import com.audio.nplayer.feature.settings.navigation.licencesScreen
import com.audio.nplayer.feature.settings.navigation.navigateToStats
import com.audio.nplayer.feature.settings.navigation.statsScreen
import com.audio.nplayer.feature.settings.navigation.manageTabsScreen
import com.audio.nplayer.feature.settings.navigation.navigateToLicences
import com.audio.nplayer.feature.settings.navigation.navigateToManageTabs
import com.audio.nplayer.feature.settings.navigation.libraryFoldersScreen
import com.audio.nplayer.feature.settings.navigation.navigateToHiddenBooks
import com.audio.nplayer.feature.settings.navigation.navigateToLibraryFolders
import com.audio.nplayer.feature.settings.navigation.navigateToSettings
import com.audio.nplayer.feature.settings.navigation.settingsScreen

/**
 * Single-Activity graph with type-safe routes. Features never navigate to each other directly;
 * they expose callbacks that are wired here. Transitions also drive the predictive-back preview.
 */
@Composable
fun ChapterNavHost(
    navController: NavHostController,
    startDestination: Any,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = { slideIn(AnimatedContentTransitionScope.SlideDirection.Start) },
        exitTransition = { fadeOut(tween(ChapterMotion.SHORT)) },
        popEnterTransition = { fadeIn(tween(ChapterMotion.MEDIUM)) },
        popExitTransition = { slideOut(AnimatedContentTransitionScope.SlideDirection.End) },
    ) {
        onboardingScreen(
            onFinished = {
                navController.navigate(
                    LibraryDestination,
                    navOptions { popUpTo<OnboardingDestination> { inclusive = true } },
                )
            },
        )
        libraryScreen(
            LibraryNavigation(
                onOpenSearch = { navController.navigateToSearch() },
                onOpenSettings = navController::navigateToSettings,
                onOpenBook = navController::navigateToBook,
                onOpenGroup = navController::navigateToGroup,
                onOpenCollection = navController::navigateToCollection,
                onEditBook = navController::navigateToEditBook,
            ),
            twoPane = LibraryTwoPane(
                enabled = { rememberUseTwoPane() },
                detail = { bookId, onClose ->
                    BookDetailRoute(bookId, BookDetailNavigation(onBack = null, onEdit = navController::navigateToEditBook, onClose = onClose))
                },
            ),
        )
        bookListScreen(onBack = navController::popBackStack, onOpenBook = navController::navigateToBook)
        searchScreen(onBack = navController::popBackStack, onOpenBook = navController::navigateToBook, onOpenGroup = navController::navigateToGroup)
        bookScreen(onBack = navController::popBackStack, onEdit = navController::navigateToEditBook)
        editBookScreen(onBack = navController::popBackStack)
        settingsScreen(
            SettingsNavigation(
                onBack = { navController.popBackStack() },
                onOpenLibraryFolders = { navController.navigateToLibraryFolders() },
                onOpenHiddenBooks = { navController.navigateToHiddenBooks() },
                onOpenManageTabs = { navController.navigateToManageTabs() },
                onOpenLicences = { navController.navigateToLicences() },
                onOpenStats = { navController.navigateToStats() },
            ),
        )
        manageTabsScreen(onBack = navController::popBackStack)
        licencesScreen(onBack = navController::popBackStack)
        statsScreen(onBack = navController::popBackStack)
        hiddenBooksScreen(onBack = navController::popBackStack)
        libraryFoldersScreen(onBack = navController::popBackStack)
    }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.slideIn(
    direction: AnimatedContentTransitionScope.SlideDirection,
): EnterTransition = slideIntoContainer(direction, tween(ChapterMotion.MEDIUM, easing = ChapterMotion.EmphasizedDecelerate)) { it / 4 } +
    fadeIn(tween(ChapterMotion.MEDIUM))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.slideOut(
    direction: AnimatedContentTransitionScope.SlideDirection,
): ExitTransition = slideOutOfContainer(direction, tween(ChapterMotion.MEDIUM, easing = ChapterMotion.EmphasizedAccelerate)) { it / 4 } +
    fadeOut(tween(ChapterMotion.SHORT))

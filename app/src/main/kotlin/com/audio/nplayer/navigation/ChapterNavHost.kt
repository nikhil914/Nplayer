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
import androidx.navigation.compose.navigation
import com.audio.nplayer.core.designsystem.theme.ChapterMotion
import com.audio.nplayer.feature.book.BookDetailNavigation
import com.audio.nplayer.feature.book.BookDetailRoute
import com.audio.nplayer.feature.book.navigation.bookScreen
import com.audio.nplayer.feature.book.navigation.editBookScreen
import com.audio.nplayer.feature.book.navigation.navigateToBook
import com.audio.nplayer.feature.book.navigation.navigateToEditBook
import com.audio.nplayer.feature.home.HomeNavigation
import com.audio.nplayer.feature.home.navigation.HomeDestination
import com.audio.nplayer.feature.home.navigation.homeScreen
import com.audio.nplayer.feature.library.LibraryNavigation
import com.audio.nplayer.feature.library.LibraryTwoPane
import com.audio.nplayer.feature.library.navigation.LibraryDestination
import com.audio.nplayer.feature.library.navigation.OnboardingDestination
import com.audio.nplayer.feature.library.navigation.SearchDestination
import com.audio.nplayer.feature.library.navigation.SearchNavigation
import com.audio.nplayer.feature.library.navigation.bookListScreen
import com.audio.nplayer.feature.library.navigation.browseFoldersScreen
import com.audio.nplayer.feature.library.navigation.browseGroupsScreen
import com.audio.nplayer.feature.library.navigation.libraryScreen
import com.audio.nplayer.feature.library.navigation.navigateToBrowseFolders
import com.audio.nplayer.feature.library.navigation.navigateToBrowseGroups
import com.audio.nplayer.feature.library.navigation.navigateToCollection
import com.audio.nplayer.feature.library.navigation.navigateToFavourites
import com.audio.nplayer.feature.library.navigation.navigateToGroup
import com.audio.nplayer.feature.library.navigation.onboardingScreen
import com.audio.nplayer.feature.library.navigation.searchScreen
import com.audio.nplayer.feature.settings.SettingsNavigation
import com.audio.nplayer.feature.settings.navigation.YouDestination
import com.audio.nplayer.feature.settings.navigation.YouNavigation
import com.audio.nplayer.feature.settings.navigation.bookmarksScreen
import com.audio.nplayer.feature.settings.navigation.hiddenBooksScreen
import com.audio.nplayer.feature.settings.navigation.homeServersScreen
import com.audio.nplayer.feature.settings.navigation.libraryFoldersScreen
import com.audio.nplayer.feature.settings.navigation.licencesScreen
import com.audio.nplayer.feature.settings.navigation.manageTabsScreen
import com.audio.nplayer.feature.settings.navigation.navigateToBookmarks
import com.audio.nplayer.feature.settings.navigation.navigateToHiddenBooks
import com.audio.nplayer.feature.settings.navigation.navigateToHomeServers
import com.audio.nplayer.feature.settings.navigation.navigateToLibraryFolders
import com.audio.nplayer.feature.settings.navigation.navigateToLicences
import com.audio.nplayer.feature.settings.navigation.navigateToManageTabs
import com.audio.nplayer.feature.settings.navigation.navigateToSettings
import com.audio.nplayer.feature.settings.navigation.navigateToStats
import com.audio.nplayer.feature.settings.navigation.settingsScreen
import com.audio.nplayer.feature.settings.navigation.statsScreen
import com.audio.nplayer.feature.settings.navigation.youScreen
import com.audio.nplayer.ui.adaptive.rememberUseTwoPane

/**
 * Single-Activity graph with type-safe routes. The four tabs are nested graphs (their stacks are
 * saved on tab switch); screens any tab can push (Book detail, group lists, Settings…) sit at the
 * top level and stay in the tab they were opened from. Features never navigate to each other
 * directly; they expose callbacks that are wired here.
 */
@Composable
fun ChapterNavHost(
    navController: NavHostController,
    startDestination: Any,
    onSelectTab: (TopTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = { if (isTabSwitch()) fadeIn(tween(ChapterMotion.SHORT)) else slideIn(AnimatedContentTransitionScope.SlideDirection.Start) },
        exitTransition = { fadeOut(tween(ChapterMotion.SHORT)) },
        popEnterTransition = { fadeIn(tween(ChapterMotion.MEDIUM)) },
        popExitTransition = { if (isTabSwitch()) fadeOut(tween(ChapterMotion.SHORT)) else slideOut(AnimatedContentTransitionScope.SlideDirection.End) },
    ) {
        onboardingScreen(
            onFinished = {
                navController.navigate(HomeGraph) { popUpTo<OnboardingDestination> { inclusive = true } }
            },
        )

        navigation<HomeGraph>(startDestination = HomeDestination) {
            homeScreen(
                HomeNavigation(
                    onOpenBook = navController::navigateToBook,
                    onOpenInProgress = { onSelectTab(TopTab.LIBRARY) },
                    onOpenLibrary = { onSelectTab(TopTab.LIBRARY) },
                    onOpenBookmarks = navController::navigateToBookmarks,
                    onConnectServer = { navController.navigateToHomeServers(add = true) },
                ),
            )
        }
        navigation<LibraryGraph>(startDestination = LibraryDestination) {
            libraryScreen(
                LibraryNavigation(
                    onOpenBook = navController::navigateToBook,
                    onOpenGroup = navController::navigateToGroup,
                    onOpenCollection = navController::navigateToCollection,
                    onOpenFavourites = navController::navigateToFavourites,
                    onEditBook = navController::navigateToEditBook,
                    onOpenManageTabs = navController::navigateToManageTabs,
                    onConnectServer = { navController.navigateToHomeServers(add = true) },
                ),
                twoPane = LibraryTwoPane(
                    enabled = { rememberUseTwoPane() },
                    detail = { bookId, onClose ->
                        BookDetailRoute(bookId, BookDetailNavigation(onBack = null, onEdit = navController::navigateToEditBook, onClose = onClose))
                    },
                ),
            )
        }
        navigation<SearchGraph>(startDestination = SearchDestination) {
            searchScreen(
                SearchNavigation(
                    onOpenBook = navController::navigateToBook,
                    onOpenGroup = navController::navigateToGroup,
                    onBrowse = navController::navigateToBrowseGroups,
                    onBrowseFolders = navController::navigateToBrowseFolders,
                    onOpenBookmarks = navController::navigateToBookmarks,
                ),
            )
        }
        navigation<YouGraph>(startDestination = YouDestination) {
            youScreen(
                YouNavigation(
                    onOpenBookmarks = navController::navigateToBookmarks,
                    onOpenStats = navController::navigateToStats,
                    onOpenHiddenBooks = navController::navigateToHiddenBooks,
                    onOpenSettings = navController::navigateToSettings,
                ),
            )
        }

        // ---- Pushed screens, reachable from any tab ----
        bookListScreen(onBack = navController::popBackStack, onOpenBook = navController::navigateToBook)
        browseGroupsScreen(onBack = navController::popBackStack, onOpenGroup = navController::navigateToGroup)
        browseFoldersScreen(onBack = navController::popBackStack, onOpenBook = navController::navigateToBook)
        bookScreen(onBack = navController::popBackStack, onEdit = navController::navigateToEditBook)
        editBookScreen(onBack = navController::popBackStack)
        bookmarksScreen(onBack = navController::popBackStack, onOpenBook = navController::navigateToBook)
        homeServersScreen(onBack = navController::popBackStack)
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

/** Moving between two tab roots: a quick crossfade instead of the push slide. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean {
    val from = TopTab.entries.firstOrNull { it.contains(initialState.destination) }
    val to = TopTab.entries.firstOrNull { it.contains(targetState.destination) }
    return from != null && to != null && from != to
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.slideIn(
    direction: AnimatedContentTransitionScope.SlideDirection,
): EnterTransition = slideIntoContainer(direction, tween(ChapterMotion.MEDIUM, easing = ChapterMotion.EmphasizedDecelerate)) { it / 4 } +
    fadeIn(tween(ChapterMotion.MEDIUM))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.slideOut(
    direction: AnimatedContentTransitionScope.SlideDirection,
): ExitTransition = slideOutOfContainer(direction, tween(ChapterMotion.MEDIUM, easing = ChapterMotion.EmphasizedAccelerate)) { it / 4 } +
    fadeOut(tween(ChapterMotion.SHORT))

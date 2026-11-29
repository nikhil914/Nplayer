package com.audio.nplayer.feature.library.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import com.audio.nplayer.core.model.GroupKind
import com.audio.nplayer.feature.library.LibraryNavigation
import com.audio.nplayer.feature.library.LibraryAdaptive
import com.audio.nplayer.feature.library.LibraryTwoPane
import com.audio.nplayer.feature.library.group.BookListRoute
import com.audio.nplayer.feature.library.onboarding.OnboardingRoute
import androidx.navigation.toRoute
import com.audio.nplayer.feature.library.browse.BrowseFoldersRoute
import com.audio.nplayer.feature.library.browse.BrowseGroupsRoute
import com.audio.nplayer.feature.library.search.SearchRoute
import kotlinx.serialization.Serializable

@Serializable data object LibraryDestination
@Serializable data object SearchDestination
@Serializable data object OnboardingDestination

/**
 * Books of one author/narrator/series/genre ([kind] + [name]), of a shelf ([collectionId] ≥ 0), or
 * of the built-in Favourites shelf ([collectionId] = [FAVOURITES]).
 */
@Serializable data class BookListDestination(val kind: String = "", val name: String = "", val collectionId: Long = -1) {
    companion object {
        const val FAVOURITES = -2L
    }
}

/** Search › Browse: every author / narrator / series / genre. */
@Serializable data class BrowseGroupsDestination(val kind: String)

/** Search › Browse › Folders. */
@Serializable data object BrowseFoldersDestination

/** Navigation out of the Search tab. */
class SearchNavigation(
    val onOpenBook: (Long) -> Unit = {},
    val onOpenGroup: (GroupKind, String) -> Unit = { _, _ -> },
    val onBrowse: (GroupKind) -> Unit = {},
    val onBrowseFolders: () -> Unit = {},
    val onOpenBookmarks: () -> Unit = {},
)

fun NavController.navigateToSearch(navOptions: NavOptions? = null) = navigate(SearchDestination, navOptions)

fun NavController.navigateToGroup(kind: GroupKind, name: String) = navigate(BookListDestination(kind = kind.name, name = name))

fun NavController.navigateToCollection(id: Long) = navigate(BookListDestination(collectionId = id))

fun NavController.navigateToFavourites() = navigate(BookListDestination(collectionId = BookListDestination.FAVOURITES))

fun NavController.navigateToBrowseGroups(kind: GroupKind) = navigate(BrowseGroupsDestination(kind.name))

fun NavController.navigateToBrowseFolders() = navigate(BrowseFoldersDestination)

/** [twoPane] enables list–detail on large windows; null keeps the single-pane layout everywhere. */
fun NavGraphBuilder.libraryScreen(navigation: LibraryNavigation, twoPane: LibraryTwoPane? = null) {
    composable<LibraryDestination> { LibraryAdaptive(navigation, twoPane) }
}

fun NavGraphBuilder.bookListScreen(onBack: () -> Unit, onOpenBook: (Long) -> Unit) {
    composable<BookListDestination> { BookListRoute(onBack = onBack, onOpenBook = onOpenBook) }
}

fun NavGraphBuilder.searchScreen(navigation: SearchNavigation) {
    composable<SearchDestination> { SearchRoute(navigation) }
}

fun NavGraphBuilder.browseGroupsScreen(onBack: () -> Unit, onOpenGroup: (GroupKind, String) -> Unit) {
    composable<BrowseGroupsDestination> { entry ->
        val kind = GroupKind.entries.firstOrNull { it.name == entry.toRoute<BrowseGroupsDestination>().kind } ?: GroupKind.AUTHOR
        BrowseGroupsRoute(kind = kind, onBack = onBack, onOpenGroup = onOpenGroup)
    }
}

fun NavGraphBuilder.browseFoldersScreen(onBack: () -> Unit, onOpenBook: (Long) -> Unit) {
    composable<BrowseFoldersDestination> { BrowseFoldersRoute(onBack = onBack, onOpenBook = onOpenBook) }
}

fun NavGraphBuilder.onboardingScreen(onFinished: () -> Unit) {
    composable<OnboardingDestination> { OnboardingRoute(onFinished = onFinished) }
}

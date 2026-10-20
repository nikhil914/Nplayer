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
import com.audio.nplayer.feature.library.search.SearchRoute
import kotlinx.serialization.Serializable

@Serializable data object LibraryDestination
@Serializable data object SearchDestination
@Serializable data object OnboardingDestination

/** Books of one author/narrator/series/genre ([kind] + [name]), or of a collection ([collectionId] ≥ 0). */
@Serializable data class BookListDestination(val kind: String = "", val name: String = "", val collectionId: Long = -1)

fun NavController.navigateToSearch(navOptions: NavOptions? = null) = navigate(SearchDestination, navOptions)

fun NavController.navigateToGroup(kind: GroupKind, name: String) = navigate(BookListDestination(kind = kind.name, name = name))

fun NavController.navigateToCollection(id: Long) = navigate(BookListDestination(collectionId = id))

/** [twoPane] enables list–detail on large windows; null keeps the single-pane layout everywhere. */
fun NavGraphBuilder.libraryScreen(navigation: LibraryNavigation, twoPane: LibraryTwoPane? = null) {
    composable<LibraryDestination> { LibraryAdaptive(navigation, twoPane) }
}

fun NavGraphBuilder.bookListScreen(onBack: () -> Unit, onOpenBook: (Long) -> Unit) {
    composable<BookListDestination> { BookListRoute(onBack = onBack, onOpenBook = onOpenBook) }
}

fun NavGraphBuilder.searchScreen(onBack: () -> Unit, onOpenBook: (Long) -> Unit, onOpenGroup: (GroupKind, String) -> Unit) {
    composable<SearchDestination> { SearchRoute(onBack = onBack, onOpenBook = onOpenBook, onOpenGroup = onOpenGroup) }
}

fun NavGraphBuilder.onboardingScreen(onFinished: () -> Unit) {
    composable<OnboardingDestination> { OnboardingRoute(onFinished = onFinished) }
}

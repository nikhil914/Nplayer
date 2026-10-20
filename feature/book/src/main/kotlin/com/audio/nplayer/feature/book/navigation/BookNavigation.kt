package com.audio.nplayer.feature.book.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.audio.nplayer.feature.book.BookDetailNavigation
import com.audio.nplayer.feature.book.BookDetailRoute
import com.audio.nplayer.feature.book.edit.EditBookRoute
import kotlinx.serialization.Serializable

@Serializable data class BookDestination(val bookId: Long)
@Serializable data class EditBookDestination(val bookId: Long)

fun NavController.navigateToBook(bookId: Long, navOptions: NavOptions? = null) =
    navigate(BookDestination(bookId), navOptions)

fun NavController.navigateToEditBook(bookId: Long) = navigate(EditBookDestination(bookId))

fun NavGraphBuilder.bookScreen(onBack: () -> Unit, onEdit: (Long) -> Unit) {
    composable<BookDestination> { entry ->
        BookDetailRoute(entry.toRoute<BookDestination>().bookId, BookDetailNavigation(onBack = onBack, onEdit = onEdit))
    }
}

fun NavGraphBuilder.editBookScreen(onBack: () -> Unit) {
    composable<EditBookDestination> { EditBookRoute(onBack = onBack) }
}

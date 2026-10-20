package com.audio.nplayer.feature.book.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavOptions
import androidx.navigation.compose.composable
import com.audio.nplayer.feature.book.BookDetailRoute
import kotlinx.serialization.Serializable

@Serializable data class BookDestination(val bookId: Long)

fun NavController.navigateToBook(bookId: Long, navOptions: NavOptions? = null) =
    navigate(BookDestination(bookId), navOptions)

fun NavGraphBuilder.bookScreen(onBack: () -> Unit) {
    composable<BookDestination> { BookDetailRoute(onBack = onBack) }
}

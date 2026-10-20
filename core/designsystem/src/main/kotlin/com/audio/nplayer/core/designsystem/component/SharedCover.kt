package com.audio.nplayer.core.designsystem.component

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * Lets any cover (Library row, Book detail, mini player) fly into Now Playing.
 * The player host provides this; covers outside it simply don't animate.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Immutable
class CoverTransition(
    val scope: SharedTransitionScope,
    /** Now Playing is open for this book (its cover is the shared target). */
    val expandedBookId: Long?,
)

val LocalCoverTransition = staticCompositionLocalOf<CoverTransition?> { null }

fun coverKey(bookId: Long) = "cover-$bookId"

/**
 * Source side of the cover transition: visible while Now Playing is not showing this book.
 * Use the same [bookId] on the Now Playing cover.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedCover(bookId: Long?): Modifier {
    val transition = LocalCoverTransition.current ?: return this
    if (bookId == null) return this
    return with(transition.scope) {
        this@sharedCover.sharedElementWithCallerManagedVisibility(
            sharedContentState = rememberSharedContentState(coverKey(bookId)),
            visible = transition.expandedBookId != bookId,
        )
    }
}

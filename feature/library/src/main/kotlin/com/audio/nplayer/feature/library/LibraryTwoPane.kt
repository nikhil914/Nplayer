package com.audio.nplayer.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

/**
 * Large-screen list–detail for the Library. [enabled] decides per window size (the app passes
 * a policy that is false on every phone, portrait or landscape); [detail] renders a book.
 */
class LibraryTwoPane(
    val enabled: @Composable () -> Boolean,
    val detail: @Composable (bookId: Long, onClose: () -> Unit) -> Unit,
)

object LibraryPaneTags {
    const val LIST = "library_list_pane"
    const val DETAIL = "library_detail_pane"
}

@Composable
internal fun LibraryAdaptive(navigation: LibraryNavigation, twoPane: LibraryTwoPane?) {
    if (twoPane == null || !twoPane.enabled()) {
        LibraryRoute(navigation)
        return
    }
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    // In two panes a book opens beside the list instead of on top of it.
    val paneNavigation = remember(navigation) {
        LibraryNavigation(
            onOpenBook = { selected = it },
            onOpenGroup = navigation.onOpenGroup,
            onOpenCollection = navigation.onOpenCollection,
            onOpenFavourites = navigation.onOpenFavourites,
            onEditBook = navigation.onEditBook,
            onOpenManageTabs = navigation.onOpenManageTabs,
            onConnectServer = navigation.onConnectServer,
        )
    }
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(LIST_WEIGHT).fillMaxHeight().testTag(LibraryPaneTags.LIST)) { LibraryRoute(paneNavigation) }
        VerticalDivider(color = ChapterTheme.colors.divider)
        Box(Modifier.weight(1f - LIST_WEIGHT).fillMaxHeight().testTag(LibraryPaneTags.DETAIL), contentAlignment = Alignment.Center) {
            val id = selected
            if (id == null) {
                EmptyState(icon = ChapterIcons.AutoStories, title = stringResource(R.string.library_pick_a_book))
            } else {
                key(id) { twoPane.detail(id) { selected = null } }
            }
        }
    }
}

private const val LIST_WEIGHT = 0.42f

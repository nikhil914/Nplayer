package com.audio.nplayer.feature.library.browse

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.audio.nplayer.core.database.repository.LibraryRepository
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.GroupKind
import com.audio.nplayer.core.model.LibraryQuery
import com.audio.nplayer.core.model.LibraryRoot
import com.audio.nplayer.core.model.LibrarySort
import com.audio.nplayer.feature.library.FolderList
import com.audio.nplayer.feature.library.FolderSection
import com.audio.nplayer.feature.library.GroupList
import com.audio.nplayer.feature.library.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class BrowseData(val books: List<BookListItem> = emptyList(), val roots: List<LibraryRoot> = emptyList()) {
    val folders: List<FolderSection>
        get() = roots.mapNotNull { root ->
            val inRoot = books.filter { it.book.libraryRootId == root.id }
            if (inRoot.isEmpty() && !root.accessLost) null else FolderSection(root, LibraryQuery.sort(inRoot, LibrarySort.TITLE))
        }
}

/** Search › Browse lists: every author, narrator, series or genre, and books by folder. */
@HiltViewModel
class BrowseViewModel @Inject constructor(repository: LibraryRepository) : ViewModel() {
    val data: StateFlow<BrowseData> = combine(repository.books, repository.roots, ::BrowseData)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BrowseData())
}

@Composable
internal fun BrowseGroupsRoute(kind: GroupKind, onBack: () -> Unit, onOpenGroup: (GroupKind, String) -> Unit, viewModel: BrowseViewModel = hiltViewModel()) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val label = stringResource(kind.labelRes)
    LargeTitleScaffold(title = label, onNavigateUp = onBack) { padding ->
        GroupList(
            groups = LibraryQuery.groups(data.books, kind),
            kind = kind,
            label = label,
            icon = kind.icon,
            onOpenGroup = onOpenGroup,
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottomContentPadding()),
        )
    }
}

@Composable
internal fun BrowseFoldersRoute(onBack: () -> Unit, onOpenBook: (Long) -> Unit, viewModel: BrowseViewModel = hiltViewModel()) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    LargeTitleScaffold(title = stringResource(R.string.library_tab_folders), onNavigateUp = onBack) { padding ->
        FolderList(
            sections = data.folders,
            onOpenBook = onOpenBook,
            onAddFolder = null,
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottomContentPadding()),
        )
    }
}

internal val GroupKind.labelRes: Int
    get() = when (this) {
        GroupKind.AUTHOR -> R.string.library_tab_authors
        GroupKind.NARRATOR -> R.string.library_tab_narrators
        GroupKind.SERIES -> R.string.library_tab_series
        GroupKind.GENRE -> R.string.library_tab_genres
    }

internal val GroupKind.icon
    get() = when (this) {
        GroupKind.AUTHOR -> ChapterIcons.Person
        GroupKind.NARRATOR -> ChapterIcons.Mic
        GroupKind.SERIES -> ChapterIcons.Stacks
        GroupKind.GENRE -> ChapterIcons.Category
    }

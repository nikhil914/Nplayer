package com.audio.nplayer.feature.book

import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.core.designsystem.theme.ChapterRadius
import com.audio.nplayer.core.designsystem.component.ChapterProgressBar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextOverflow
import com.audio.nplayer.core.designsystem.component.ChoiceDialog
import com.audio.nplayer.core.designsystem.component.ConfirmDialog
import com.audio.nplayer.core.designsystem.component.DialogChoice
import com.audio.nplayer.core.designsystem.component.TextInputDialog
import com.audio.nplayer.core.designsystem.component.TopBarAction
import com.audio.nplayer.core.model.CollectionSummary
import com.audio.nplayer.core.designsystem.R as DesignR
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.component.ChapterListRow
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.NoteDialog
import com.audio.nplayer.core.designsystem.component.PillButton
import com.audio.nplayer.core.designsystem.component.RatingStars
import com.audio.nplayer.core.designsystem.component.SectionHeader
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.component.formatDuration
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.Book
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.Bookmark
import com.audio.nplayer.core.model.Chapter
import com.audio.nplayer.core.model.FinishSummary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Navigation out of Book detail. [onBack] is null in the large-screen pane (no up button there). */
class BookDetailNavigation(
    val onBack: (() -> Unit)? = null,
    val onEdit: (Long) -> Unit = {},
    /** The book was hidden: leave the screen / clear the pane. */
    val onClose: () -> Unit = { onBack?.invoke() },
)

@Composable
fun BookDetailRoute(bookId: Long, navigation: BookDetailNavigation, modifier: Modifier = Modifier) {
    val viewModel = hiltViewModel<BookDetailViewModel, BookDetailViewModel.Factory>(key = "book_$bookId") { it.create(bookId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val collections by viewModel.collections.collectAsStateWithLifecycle()
    val event by viewModel.events.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(event) {
        val e = event ?: return@LaunchedEffect
        viewModel.consumeEvent()
        when (e) {
            BookDetailEvent.HIDDEN -> navigation.onClose()
            BookDetailEvent.PROGRESS_RESET -> snackbar.showSnackbar(resources.getString(R.string.book_progress_reset))
            BookDetailEvent.ADDED_TO_COLLECTION -> snackbar.showSnackbar(resources.getString(R.string.book_added_to_collection))
            BookDetailEvent.CHAPTERS_APPLIED -> snackbar.showSnackbar(resources.getString(R.string.book_suggest_applied))
            BookDetailEvent.DETAILS_APPLIED -> snackbar.showSnackbar(resources.getString(R.string.book_lookup_applied))
        }
    }
    var dialog by rememberSaveable { mutableStateOf<BookDialog?>(null) }
    BookDetailScreen(
        state = state,
        modifier = modifier,
        onBack = navigation.onBack,
        snackbar = snackbar,
        callbacks = BookDetailCallbacks(
            onPlay = viewModel::onPlayClicked,
            onChapter = viewModel::playChapter,
            onBookmark = viewModel::playBookmark,
            onToggleFavorite = viewModel::toggleFavorite,
            onEdit = { navigation.onEdit(bookId) },
            onMarkFinished = viewModel::markFinished,
            onMarkUnfinished = viewModel::markUnfinished,
            onResetProgress = { dialog = BookDialog.RESET },
            onAddToCollection = { dialog = if (collections.isEmpty()) BookDialog.NEW_COLLECTION else BookDialog.COLLECTION },
            onHide = { dialog = BookDialog.HIDE },
            onSuggestChapters = { dialog = BookDialog.SUGGEST_CHAPTERS },
            onFindDetails = viewModel::findDetails,
            onRate = viewModel::setRating,
            onReviewNote = viewModel::setReviewNote,
        ),
    )
    val lookup by viewModel.lookupState.collectAsStateWithLifecycle()
    lookup?.let { LookupDialog(it, onPick = viewModel::applyDetails, onDismiss = viewModel::closeLookup) }
    BookDialogs(dialog, collections, viewModel, onDialog = { dialog = it })
}

internal enum class BookDialog { RESET, HIDE, COLLECTION, NEW_COLLECTION, SUGGEST_CHAPTERS }

@Composable
private fun BookDialogs(dialog: BookDialog?, collections: List<CollectionSummary>, viewModel: BookDetailViewModel, onDialog: (BookDialog?) -> Unit) {
    val dismiss = { onDialog(null) }
    when (dialog) {
        null -> Unit
        BookDialog.SUGGEST_CHAPTERS -> {
            val suggest by viewModel.suggestState.collectAsStateWithLifecycle()
            val chapterName = stringResource(R.string.book_suggest_chapter_name)
            SuggestChaptersDialog(
                state = suggest,
                onStart = viewModel::suggestChapters,
                onApply = { starts ->
                    viewModel.applySuggestions(starts) { n -> String.format(chapterName, n) }
                    dismiss()
                },
                onCancel = { viewModel.discardSuggestions(); dismiss() },
                onDismiss = dismiss,
            )
        }
        BookDialog.RESET -> ConfirmDialog(
            title = stringResource(R.string.book_reset_title),
            body = stringResource(R.string.book_reset_body),
            confirmText = stringResource(R.string.book_reset_confirm),
            onConfirm = { viewModel.resetProgress(); dismiss() },
            onDismiss = dismiss,
            destructive = true,
        )
        BookDialog.HIDE -> ConfirmDialog(
            title = stringResource(R.string.book_hide_title),
            body = stringResource(R.string.book_hide_body),
            confirmText = stringResource(R.string.book_menu_hide),
            onConfirm = { viewModel.hide(); dismiss() },
            onDismiss = dismiss,
        )
        BookDialog.COLLECTION -> ChoiceDialog(
            title = stringResource(R.string.book_menu_add_to_collection),
            choices = collections.map { DialogChoice(it.id, it.name) },
            onPick = { viewModel.addToCollection(it); dismiss() },
            onDismiss = dismiss,
            extraActionText = stringResource(R.string.book_new_collection),
            onExtraAction = { onDialog(BookDialog.NEW_COLLECTION) },
        )
        BookDialog.NEW_COLLECTION -> TextInputDialog(
            title = stringResource(R.string.book_new_collection),
            label = stringResource(R.string.book_collection_name),
            initial = "",
            onConfirm = { viewModel.createCollection(it); dismiss() },
            onDismiss = dismiss,
        )
    }
}

internal class BookDetailCallbacks(
    val onPlay: () -> Unit = {},
    val onChapter: (Chapter) -> Unit = {},
    val onBookmark: (Bookmark) -> Unit = {},
    val onToggleFavorite: () -> Unit = {},
    val onEdit: () -> Unit = {},
    val onMarkFinished: () -> Unit = {},
    val onMarkUnfinished: () -> Unit = {},
    val onResetProgress: () -> Unit = {},
    val onAddToCollection: () -> Unit = {},
    val onHide: () -> Unit = {},
    val onSuggestChapters: () -> Unit = {},
    val onFindDetails: () -> Unit = {},
    val onRate: (Int?) -> Unit = {},
    val onReviewNote: (String) -> Unit = {},
)

/** Cover, metadata, Play/Resume, description, chapter list and bookmarks. */
@Composable
internal fun BookDetailScreen(
    state: BookDetailUiState,
    onBack: (() -> Unit)?,
    callbacks: BookDetailCallbacks,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val ready = state as? BookDetailUiState.Ready
    val title = ready?.book?.title ?: stringResource(R.string.book_title_placeholder)
    val bottom = bottomContentPadding(extra = 0.dp)
    LargeTitleScaffold(
        title = title,
        modifier = modifier,
        onNavigateUp = onBack,
        actions = { if (ready != null) BookActions(ready.book, callbacks) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottom + 16.dp),
        ) {
            when (state) {
                BookDetailUiState.Loading -> Unit
                BookDetailUiState.NotFound -> item { EmptyState(ChapterIcons.MenuBook, stringResource(R.string.book_not_found)) }
                is BookDetailUiState.Ready -> {
                    item(key = "header") { BookHeader(state, callbacks.onPlay) }
                    if (state.book.status == BookStatus.FINISHED) {
                        item(key = "finished") { FinishedCard(state.book, state.finish, callbacks) }
                    }
                    item(key = "about") { AboutBook(state.book) }
                    if (state.chapters.isNotEmpty()) {
                        item(key = "chapters-header") { SectionHeader(stringResource(R.string.book_section_chapters), Modifier.padding(start = 16.dp)) }
                        chapterItems(state.chapters, state.currentChapterIndex, callbacks.onChapter)
                    }
                    if (state.bookmarks.isNotEmpty()) {
                        item(key = "bookmarks-header") { SectionHeader(stringResource(R.string.book_section_bookmarks), Modifier.padding(start = 16.dp)) }
                        bookmarkItems(state.bookmarks, callbacks.onBookmark)
                    }
                }
            }
        }
    }
}

@Composable
private fun BookActions(book: Book, callbacks: BookDetailCallbacks) {
    var menu by remember { mutableStateOf(false) }
    TopBarAction(
        icon = if (book.isFavorite) ChapterIcons.FavoriteFilled else ChapterIcons.Favorite,
        contentDescription = stringResource(if (book.isFavorite) R.string.book_unfavorite else R.string.book_favorite),
        onClick = callbacks.onToggleFavorite,
    )
    Box {
        TopBarAction(ChapterIcons.MoreVert, stringResource(DesignR.string.cd_more_options)) { menu = true }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = ChapterTheme.shapes.menu, containerColor = ChapterTheme.colors.sheet) {
            val item = @Composable { label: Int, action: () -> Unit ->
                DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = { menu = false; action() })
            }
            item(R.string.book_menu_edit, callbacks.onEdit)
            if (book.status == BookStatus.FINISHED) item(R.string.book_menu_mark_unfinished, callbacks.onMarkUnfinished)
            else item(R.string.book_menu_mark_finished, callbacks.onMarkFinished)
            item(R.string.book_menu_reset, callbacks.onResetProgress)
            item(R.string.book_menu_add_to_collection, callbacks.onAddToCollection)
            item(R.string.book_menu_find_details, callbacks.onFindDetails)
            if (book.totalDurationMs >= SUGGEST_MIN_BOOK_MS) item(R.string.book_menu_suggest_chapters, callbacks.onSuggestChapters)
            item(R.string.book_menu_hide, callbacks.onHide)
        }
    }
}

/** Chapter suggestions are offered for books of at least 20 minutes. */
private const val SUGGEST_MIN_BOOK_MS = 20 * 60_000L

/** Finished books: when, the listener's rating and their note. */
@Composable
private fun FinishedCard(book: Book, finish: FinishSummary?, callbacks: BookDetailCallbacks) {
    val colors = ChapterTheme.colors
    var editing by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        finish?.let {
            val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(Instant.ofEpochMilli(it.finishedAt).atZone(ZoneId.systemDefault()))
            val times = if (it.timesFinished > 1) " · " + pluralStringResource(R.plurals.book_times_finished, it.timesFinished, it.timesFinished) else ""
            Text(stringResource(R.string.book_finished_on, date) + times, style = ChapterTheme.typography.listSubtitle, color = colors.onSurfaceMuted, textAlign = TextAlign.Center)
        }
        RatingStars(book.rating, callbacks.onRate)
        book.reviewNote?.let { Text(it, style = ChapterTheme.typography.body, color = colors.onSurface, textAlign = TextAlign.Center) }
        TextButton(onClick = { editing = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(if (book.reviewNote == null) R.string.book_add_note else R.string.book_edit_note), color = colors.accentText, style = ChapterTheme.typography.label)
        }
    }
    if (editing) {
        NoteDialog(
            title = stringResource(if (book.reviewNote == null) R.string.book_add_note else R.string.book_edit_note),
            label = stringResource(R.string.book_note_label),
            initial = book.reviewNote.orEmpty(),
            onSave = { callbacks.onReviewNote(it); editing = false },
            onDismiss = { editing = false },
        )
    }
}

/** Series, genre, year and the (expandable) description. */
@Composable
private fun AboutBook(book: Book) {
    val facts = listOfNotNull(
        book.series?.let { s -> book.seriesIndex?.let { stringResource(R.string.book_series_index, formatIndex(it), s) } ?: s },
        book.genre,
        book.year?.toString(),
    )
    if (facts.isEmpty() && book.description.isNullOrBlank()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (facts.isNotEmpty()) {
            Text(facts.joinToString(" · "), style = ChapterTheme.typography.listSubtitle, color = ChapterTheme.colors.onSurfaceMuted, textAlign = TextAlign.Center)
        }
        book.description?.takeIf { it.isNotBlank() }?.let { text ->
            Text(
                text = text,
                style = ChapterTheme.typography.body,
                color = ChapterTheme.colors.onSurface,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 12.dp).clickable(onClickLabel = stringResource(R.string.book_description_toggle)) { expanded = !expanded },
            )
        }
    }
}

private fun formatIndex(index: Float): String = if (index % 1f == 0f) index.toInt().toString() else index.toString()

@Composable
private fun BookHeader(state: BookDetailUiState.Ready, onPlay: () -> Unit) {
    val book = state.book
    val colors = ChapterTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BookCover(book.coverUri, book.title, Modifier.fillMaxWidth(0.62f).aspectRatio(1f), shape = ChapterTheme.shapes.artworkHero)
        Spacer(Modifier.height(10.dp))
        book.author?.let { Text(it, style = ChapterTheme.typography.listTitle, color = colors.onSurface, textAlign = TextAlign.Center) }
        book.narrator?.let { Text(it, style = ChapterTheme.typography.listSubtitle, color = colors.onSurfaceMuted, textAlign = TextAlign.Center) }
        val durationText = formatDuration(book.totalDurationMs)
        if (state.isCurrent && book.totalDurationMs > 0) {
            ChapterProgressBar(
                progress = { (state.positionMs.toFloat() / book.totalDurationMs).coerceIn(0f, 1f) },
                modifier = Modifier.padding(top = 4.dp).fillMaxWidth(0.6f),
            )
            Text(stringResource(R.string.book_progress, formatClock(state.positionMs), formatClock(book.totalDurationMs)), style = ChapterTheme.typography.time, color = colors.onSurfaceMuted)
        } else {
            Text(
                if (book.status == BookStatus.FINISHED) stringResource(R.string.book_finished) + " · " + durationText else durationText,
                style = ChapterTheme.typography.time,
                color = colors.onSurfaceMuted,
            )
        }
        Spacer(Modifier.height(12.dp))
        if (book.isMissing) {
            Text(stringResource(R.string.book_missing), style = ChapterTheme.typography.body, color = colors.error, textAlign = TextAlign.Center)
        } else {
            val label = when {
                state.isPlaying -> R.string.book_pause
                book.status == BookStatus.FINISHED -> R.string.book_start_again
                state.isCurrent || book.status == BookStatus.IN_PROGRESS -> R.string.book_resume
                else -> R.string.book_play
            }
            PillButton(stringResource(label), onPlay, Modifier.fillMaxWidth(0.7f))
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun LazyListScope.chapterItems(chapters: List<Chapter>, currentIndex: Int, onChapter: (Chapter) -> Unit) {
    itemsIndexed(chapters, key = { _, c -> "c${c.id}" }) { index, chapter ->
        GroupedRow(index, chapters.size) {
            ChapterListRow(
                number = index + 1,
                count = chapters.size,
                title = chapter.title,
                trailing = formatClock(chapter.durationMs),
                isCurrent = index == currentIndex,
                onClick = { onChapter(chapter) },
            )
        }
    }
}

private fun LazyListScope.bookmarkItems(bookmarks: List<Bookmark>, onBookmark: (Bookmark) -> Unit) {
    itemsIndexed(bookmarks, key = { _, b -> "b${b.id}" }) { index, bookmark ->
        GroupedRow(index, bookmarks.size) {
            ChapterListRow(
                number = index + 1,
                count = bookmarks.size,
                title = bookmark.title ?: formatClock(bookmark.globalPositionMs),
                subtitle = bookmark.note,
                trailing = formatClock(bookmark.globalPositionMs),
                isCurrent = false,
                onClick = { onBookmark(bookmark) },
            )
        }
    }
}

/** One row of a One UI card group spread across lazy items (rounded outer corners, inset dividers). */
@Composable
private fun GroupedRow(index: Int, count: Int, content: @Composable () -> Unit) {
    val r = ChapterRadius.xl
    val shape = RoundedCornerShape(
        topStart = if (index == 0) r else 0.dp, topEnd = if (index == 0) r else 0.dp,
        bottomStart = if (index == count - 1) r else 0.dp, bottomEnd = if (index == count - 1) r else 0.dp,
    )
    Column(Modifier.padding(horizontal = 16.dp).clip(shape).background(ChapterTheme.colors.card)) {
        content()
        if (index < count - 1) HorizontalDivider(Modifier.padding(start = 60.dp, end = 20.dp), color = ChapterTheme.colors.divider)
    }
}

internal val PreviewBook = Book(1, "The Long Voyage", "A. Writer", "N. Reader", null, null, null, null, null, "c://1", null, 36_000_000, 0, null, BookStatus.IN_PROGRESS, null, false, false)
internal val PreviewChapters = listOf("Departure", "At Sea", "The Storm", "Landfall").mapIndexed { i, t -> Chapter(i.toLong(), 1, 1, t, 0, 1_800_000, i * 1_800_000L) }

@PreviewLightDark
@Composable
private fun BookDetailPreview() {
    ChapterTheme {
        BookDetailScreen(
            BookDetailUiState.Ready(PreviewBook, PreviewChapters, emptyList(), isCurrent = true, isPlaying = false, currentChapterIndex = 1, positionMs = 2_400_000),
            onBack = {},
            callbacks = BookDetailCallbacks(),
        )
    }
}

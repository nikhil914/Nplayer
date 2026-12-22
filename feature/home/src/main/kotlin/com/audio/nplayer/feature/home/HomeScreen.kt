package com.audio.nplayer.feature.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.component.AddBooksSheet
import com.audio.nplayer.core.designsystem.component.BookCover
import com.audio.nplayer.core.designsystem.component.CardGroup
import com.audio.nplayer.core.designsystem.component.ChapterProgressBar
import com.audio.nplayer.core.designsystem.component.ChapterProgressRing
import com.audio.nplayer.core.designsystem.component.ChapterSegmentedProgress
import com.audio.nplayer.core.designsystem.component.EmptyState
import com.audio.nplayer.core.designsystem.component.HideMiniPlayer
import com.audio.nplayer.core.designsystem.component.LargeTitleScaffold
import com.audio.nplayer.core.designsystem.component.LocalAppChrome
import com.audio.nplayer.core.designsystem.component.OnTabReselected
import com.audio.nplayer.core.designsystem.component.PillButton
import com.audio.nplayer.core.designsystem.component.SectionHeader
import com.audio.nplayer.core.designsystem.component.SwitchRow
import com.audio.nplayer.core.designsystem.component.TopBarAction
import com.audio.nplayer.core.designsystem.component.bottomContentPadding
import com.audio.nplayer.core.designsystem.component.formatClock
import com.audio.nplayer.core.designsystem.component.formatDuration
import com.audio.nplayer.core.designsystem.component.formatTimeLeft
import com.audio.nplayer.core.designsystem.component.sharedCover
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.BookListItem
import com.audio.nplayer.core.model.BookStatus
import com.audio.nplayer.core.model.SleepStop
import com.audio.nplayer.core.designsystem.R as DesignR

/** Navigation out of Home. */
data class HomeNavigation(
    val onOpenBook: (Long) -> Unit = {},
    /** "See all" on Also in progress: Library › Books filtered to In progress. */
    val onOpenInProgress: () -> Unit = {},
    val onOpenLibrary: () -> Unit = {},
    val onOpenBookmarks: () -> Unit = {},
    val onConnectServer: () -> Unit = {},
)

/** Home's tab key for re-tap events (matches the shell's tab name). */
const val HOME_TAB = "HOME"

@Composable
internal fun HomeRoute(navigation: HomeNavigation, viewModel: HomeViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { viewModel.addFolder(it.toString()) }
    }
    val requestStorage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), viewModel::onStoragePermission)
    val chrome = LocalAppChrome.current
    val nav = remember(navigation) {
        navigation.copy(onOpenInProgress = { viewModel.filterLibraryInProgress(); navigation.onOpenInProgress() })
    }
    HomeScreen(
        state = state,
        navigation = nav,
        actions = HomeActions(
            onHeroAction = viewModel::onHeroAction,
            onSleep = { if (state.sleep.running) chrome.openNowPlaying() else viewModel.resumeWithSleepTimer() },
            onOpenPlayer = chrome.openNowPlaying,
            onPlay = viewModel::play,
            onPlayBookmark = viewModel::playBookmark,
            onMarkFinished = viewModel::markFinished,
            onSectionVisible = viewModel::setSectionVisible,
            onRescan = viewModel::rescan,
            onRetryNotice = viewModel::retryNotice,
            onPlayFromSleepStop = viewModel::playFromSleepStop,
            onDismissSleepStop = viewModel::dismissSleepStop,
            onAddFolder = { pickFolder.launch(null) },
            onScanDevice = { requestStorage.launch(viewModel.deviceStoragePermission) },
        ),
    )
}

internal class HomeActions(
    val onHeroAction: () -> Unit = {},
    val onSleep: () -> Unit = {},
    val onOpenPlayer: () -> Unit = {},
    val onPlay: (Long) -> Unit = {},
    val onPlayBookmark: (BookmarkEntry) -> Unit = {},
    val onMarkFinished: (Long) -> Unit = {},
    val onSectionVisible: (HomeSection, Boolean) -> Unit = { _, _ -> },
    val onRescan: () -> Unit = {},
    val onRetryNotice: () -> Unit = {},
    val onPlayFromSleepStop: (Long) -> Unit = {},
    val onDismissSleepStop: () -> Unit = {},
    val onAddFolder: () -> Unit = {},
    val onScanDevice: () -> Unit = {},
)

private enum class HomeSheet { ADD_BOOKS, EDIT }

@Composable
internal fun HomeScreen(state: HomeUiState, navigation: HomeNavigation, actions: HomeActions) {
    var sheet by rememberSaveable { mutableStateOf<HomeSheet?>(null) }
    val listState = rememberLazyListState()
    OnTabReselected(HOME_TAB) { listState.animateScrollToItem(0) }
    // Mini player hand-off (M4): it would repeat the hero, so it steps aside while the hero shows.
    val heroShowsLoaded = state.content.hero?.isLoaded == true
    val heroVisible by remember(listState) { derivedStateOf { listState.visibleFraction(HERO_KEY) >= 0.5f } }
    HideMiniPlayer(heroShowsLoaded && heroVisible)

    LargeTitleScaffold(
        title = stringResource(state.greeting.labelRes),
        tabRoot = true,
        actions = { HomeMenu(onAddBooks = { sheet = HomeSheet.ADD_BOOKS }, onRescan = actions.onRescan, onEdit = { sheet = HomeSheet.EDIT }) },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().testTag(HOME_LIST_TAG),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottomContentPadding()),
        ) {
            homeContent(state, navigation, actions, onAddBooks = { sheet = HomeSheet.ADD_BOOKS })
        }
    }

    when (sheet) {
        HomeSheet.ADD_BOOKS -> AddBooksSheet(
            onDismiss = { sheet = null },
            onAddFolder = actions.onAddFolder,
            onScanDevice = actions.onScanDevice,
            onConnectServer = navigation.onConnectServer,
        )
        HomeSheet.EDIT -> EditHomeSheet(state.hiddenSections, actions.onSectionVisible) { sheet = null }
        null -> Unit
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.homeContent(
    state: HomeUiState,
    navigation: HomeNavigation,
    actions: HomeActions,
    onAddBooks: () -> Unit,
) {
    val content = state.content
    if (state.loading) return
    if (content.isEmpty) {
        item("empty") { HomeEmpty(actions, navigation) }
        return
    }
    item("subtitle") { Subtitle(content.inProgressCount, state.weekMs) }
    state.notice?.let { notice -> item("notice") { NoticeCard(notice, actions.onRetryNotice) } }
    state.dozedOff?.let { dozed -> item("dozed") { DozedOffCard(dozed, actions) } }
    val hero = content.hero
    when {
        hero != null -> item(HERO_KEY) { HeroCard(hero, state, navigation, actions) }
        content.allCaughtUp -> item(HERO_KEY) { CaughtUpCard(navigation.onOpenLibrary) }
    }
    for (section in HomeSection.entries) {
        if (section in state.hiddenSections) continue
        when (section) {
            HomeSection.ALSO_IN_PROGRESS -> if (content.alsoInProgress.isNotEmpty()) {
                item("s_progress") {
                    CoverSection(
                        title = stringResource(R.string.home_section_in_progress),
                        onSeeAll = navigation.onOpenInProgress,
                        books = content.alsoInProgress,
                        caption = { formatTimeLeft(it.remainingMs) },
                        onOpen = navigation.onOpenBook,
                        onPlay = actions.onPlay,
                        onMarkFinished = actions.onMarkFinished,
                        showRing = true,
                    )
                }
            }
            HomeSection.NEXT_IN_SERIES -> if (content.nextInSeries.isNotEmpty()) {
                item("s_series") {
                    val byId = content.nextInSeries.associateBy { it.item.book.id }
                    CoverSection(
                        title = stringResource(R.string.home_section_series),
                        books = content.nextInSeries.map { it.item },
                        caption = { item -> byId[item.book.id]?.let { stringResource(R.string.home_series_position, it.position, it.total) } },
                        onOpen = navigation.onOpenBook,
                        onPlay = actions.onPlay,
                    )
                }
            }
            HomeSection.RECENTLY_ADDED -> if (content.recentlyAdded.isNotEmpty()) {
                item("s_recent") {
                    CoverSection(
                        title = stringResource(R.string.home_section_recent),
                        books = content.recentlyAdded,
                        caption = { formatDuration(it.book.totalDurationMs) },
                        onOpen = navigation.onOpenBook,
                        onPlay = actions.onPlay,
                    )
                }
            }
            HomeSection.RECENT_BOOKMARKS -> if (content.recentBookmarks.isNotEmpty()) {
                item("s_bookmarks") { BookmarksSection(content.recentBookmarks, navigation.onOpenBookmarks, actions.onPlayBookmark) }
            }
        }
    }
    if (hero == null && !content.allCaughtUp) {
        item("add") {
            Box(Modifier.fillMaxWidth().padding(top = 24.dp), contentAlignment = Alignment.Center) {
                PillButton(stringResource(R.string.home_menu_add_books), onClick = onAddBooks)
            }
        }
    }
}

@Composable
private fun Subtitle(inProgress: Int, weekMs: Long) {
    val parts = buildList {
        if (inProgress > 0) add(pluralStringResource(R.plurals.home_subtitle_in_progress, inProgress, inProgress))
        if (weekMs >= 60_000) add(stringResource(R.string.home_subtitle_week, formatDuration(weekMs)))
    }
    if (parts.isEmpty()) return
    Text(
        parts.joinToString(" · "),
        style = ChapterTheme.typography.listSubtitle,
        color = ChapterTheme.colors.onSurfaceMuted,
        modifier = Modifier.padding(start = ChapterTheme.spacing.gutter + 4.dp, end = ChapterTheme.spacing.gutter, bottom = 12.dp),
    )
}

// ---------------- Hero ----------------

@Composable
private fun HeroCard(hero: Hero, state: HomeUiState, navigation: HomeNavigation, actions: HomeActions) {
    val colors = ChapterTheme.colors
    val book = hero.item.book
    val finished = book.status == BookStatus.FINISHED && !hero.isLoaded
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = ChapterTheme.spacing.gutter, vertical = 4.dp)
            .clip(HeroShape)
            .background(colors.card)
            .clickable { navigation.onOpenBook(book.id) }
            .padding(16.dp)
            .testTag(HERO_TAG),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            BookCover(
                book.coverUri,
                book.title,
                Modifier
                    .size(112.dp)
                    .then(if (hero.isLoaded) Modifier.sharedCover(book.id) else Modifier)
                    .clip(ChapterTheme.shapes.artworkHero)
                    .clickable(onClickLabel = stringResource(R.string.home_open_player)) {
                        if (hero.isLoaded) actions.onOpenPlayer() else navigation.onOpenBook(book.id)
                    },
                shape = ChapterTheme.shapes.artworkHero,
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                if (hero.isFresh) {
                    Text(stringResource(R.string.home_start_listening), style = ChapterTheme.typography.eyebrow, color = colors.accentText)
                    Spacer(Modifier.height(2.dp))
                }
                Text(book.title, style = ChapterTheme.typography.listTitle, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                book.author?.let { Text(it, style = ChapterTheme.typography.listSubtitle, color = colors.onSurfaceMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                state.heroChapterTitle?.let { title ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (state.heroChapterNumber > 0) stringResource(R.string.home_chapter_line, state.heroChapterNumber, title) else title,
                        style = ChapterTheme.typography.label,
                        color = colors.accentText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!hero.isFresh) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val progress = { hero.item.progress }
                        if (state.heroSegments.isNotEmpty()) {
                            ChapterSegmentedProgress(progress, state.heroSegments, Modifier.weight(1f), finished = finished)
                        } else {
                            ChapterProgressBar(progress, Modifier.weight(1f), finished = finished)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.home_percent, (hero.item.progress * 100).toInt()),
                            style = ChapterTheme.typography.time,
                            color = colors.onSurfaceMuted,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(heroMeta(hero, state.defaultSpeed), style = ChapterTheme.typography.caption, color = colors.onSurfaceMuted, maxLines = 1)
            }
        }
        Spacer(Modifier.height(16.dp))
        HeroButtons(hero, state.sleep, actions)
    }
}

@Composable
private fun heroMeta(hero: Hero, defaultSpeed: Float): String {
    val item = hero.item
    val time = when {
        hero.isFresh || item.globalPositionMs == 0L -> formatDuration(item.book.totalDurationMs)
        else -> formatTimeLeft(item.remainingMs)
    }
    val speed = item.book.playbackSpeed?.takeIf { it != defaultSpeed }
    return if (speed == null) time else stringResource(R.string.home_subtitle_join, time, stringResource(R.string.home_speed, speedText(speed)))
}

private fun speedText(speed: Float): String =
    if (speed * 100 % 10 == 0f) String.format(java.util.Locale.getDefault(), "%.1f", speed) else String.format(java.util.Locale.getDefault(), "%.2f", speed)

@Composable
private fun HeroButtons(hero: Hero, sleep: HomeSleep, actions: HomeActions) {
    val colors = ChapterTheme.colors
    val haptics = ChapterTheme.haptics
    // At night the moon is the emphasised (filled) choice and Resume steps back to tonal.
    val night = sleep.night && !sleep.running
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            onClick = {
                if (hero.action == HeroAction.PAUSE) haptics.pause() else haptics.play()
                actions.onHeroAction()
            },
            shape = ChapterTheme.shapes.pill,
            color = if (night) colors.accentContainer else colors.accent,
            contentColor = if (night) colors.onAccentContainer else colors.onAccent,
            modifier = Modifier.weight(1f).heightIn(min = 56.dp).testTag(HERO_ACTION_TAG),
        ) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                ChapterIconImage(hero.action.icon, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(hero.action.labelRes), style = ChapterTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(12.dp))
        val description = when {
            sleep.endOfChapter -> stringResource(R.string.home_sleep_end_of_chapter)
            sleep.minutesLeft != null -> stringResource(R.string.home_sleep_running, sleep.minutesLeft)
            else -> stringResource(R.string.home_sleep_resume, sleep.defaultMinutes)
        }
        Surface(
            onClick = { haptics.confirm(); actions.onSleep() },
            shape = MoonShape,
            color = if (night) colors.accent else colors.accentContainer,
            contentColor = if (night) colors.onAccent else colors.onAccentContainer,
            modifier = Modifier.size(56.dp).semantics { contentDescription = description }.testTag(HERO_SLEEP_TAG),
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    sleep.endOfChapter -> Text(stringResource(R.string.home_sleep_end), style = ChapterTheme.typography.label, fontWeight = FontWeight.SemiBold)
                    sleep.minutesLeft != null -> Text(stringResource(R.string.home_sleep_minutes, sleep.minutesLeft), style = ChapterTheme.typography.label, fontWeight = FontWeight.SemiBold)
                    else -> ChapterIconImage(ChapterIcons.Bedtime, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun CaughtUpCard(onBrowse: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = ChapterTheme.spacing.gutter, vertical = 4.dp).clip(HeroShape).background(ChapterTheme.colors.card).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EmptyState(
            icon = ChapterIcons.Check,
            title = stringResource(R.string.home_caught_up_title),
            body = stringResource(R.string.home_caught_up_body),
            actionLabel = stringResource(R.string.home_browse_library),
            onAction = onBrowse,
        )
    }
}

@Composable
private fun HomeEmpty(actions: HomeActions, navigation: HomeNavigation) {
    Column(Modifier.fillMaxWidth().padding(top = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        EmptyState(
            icon = ChapterIcons.AutoStories,
            title = stringResource(R.string.home_empty_title),
            body = stringResource(R.string.home_empty_body),
        )
        PillButton(
            stringResource(R.string.home_empty_add_folder),
            onClick = actions.onAddFolder,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp),
        )
        TextButton(onClick = actions.onScanDevice) {
            Text(stringResource(DesignR.string.add_books_scan), color = ChapterTheme.colors.accentText, style = ChapterTheme.typography.label)
        }
        TextButton(onClick = navigation.onConnectServer) {
            Text(stringResource(DesignR.string.add_books_server), color = ChapterTheme.colors.accentText, style = ChapterTheme.typography.label)
        }
    }
}

@Composable
private fun NoticeCard(notice: HomeNotice, onRetry: () -> Unit) {
    val colors = ChapterTheme.colors
    val (text, retry) = when (notice) {
        is HomeNotice.Scanning -> pluralStringResource(R.plurals.home_notice_scanning, notice.booksFound, notice.booksFound) to false
        HomeNotice.ScanFailed -> stringResource(R.string.home_notice_scan_failed) to true
        is HomeNotice.SyncFailed -> stringResource(R.string.home_notice_sync_failed, notice.server) to true
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = ChapterTheme.spacing.gutter, vertical = 4.dp)
            .clip(ChapterTheme.shapes.cardGroup)
            .background(colors.secondaryContainer)
            .padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChapterIconImage(if (retry) ChapterIcons.Info else ChapterIcons.Refresh, contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = ChapterTheme.typography.label, color = colors.onSecondaryContainer, modifier = Modifier.weight(1f))
        if (retry) {
            TextButton(onClick = onRetry) { Text(stringResource(R.string.home_notice_try_again), color = colors.onSecondaryContainer) }
        }
    }
}

/** "Fell asleep?" with one or two earlier places to go back to. */
@Composable
private fun DozedOffCard(dozed: DozedOff, actions: HomeActions) {
    val colors = ChapterTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = ChapterTheme.spacing.gutter, vertical = 4.dp)
            .clip(ChapterTheme.shapes.cardGroup)
            .background(colors.secondaryContainer)
            .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 12.dp)
            .testTag(DOZED_TAG),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChapterIconImage(ChapterIcons.Bedtime, contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.home_dozed_title), style = ChapterTheme.typography.listTitle, color = colors.onSecondaryContainer, modifier = Modifier.weight(1f))
            IconButton(onClick = actions.onDismissSleepStop) {
                ChapterIconImage(ChapterIcons.Close, contentDescription = stringResource(R.string.home_dozed_dismiss), tint = colors.onSecondaryContainer, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            stringResource(R.string.home_dozed_body, dozed.title, formatClock(dozed.stop.stoppedMs)),
            style = ChapterTheme.typography.listSubtitle,
            color = colors.onSecondaryContainer,
            modifier = Modifier.padding(end = 12.dp, bottom = 4.dp),
        )
        dozed.stop.offers.forEach { offer ->
            val label = when (offer.place) {
                SleepStop.Place.LAST_TOUCH -> R.string.home_dozed_last_touch
                SleepStop.Place.TIMER_START -> R.string.home_dozed_timer_start
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(end = 12.dp)
                    .clip(ChapterTheme.shapes.pill)
                    .clickable { actions.onPlayFromSleepStop(offer.positionMs) }
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChapterIconImage(ChapterIcons.Play, contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text(stringResource(label, formatClock(offer.positionMs)), style = ChapterTheme.typography.label, color = colors.onSecondaryContainer)
            }
        }
    }
}

// ---------------- Sections ----------------

@Composable
private fun SectionTitle(title: String, onSeeAll: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(top = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionHeader(title, Modifier.weight(1f).padding(start = ChapterTheme.spacing.gutter))
        if (onSeeAll != null) {
            TextButton(onClick = onSeeAll, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(DesignR.string.see_all), color = ChapterTheme.colors.accentText, style = ChapterTheme.typography.label)
            }
        }
    }
}

@Composable
private fun CoverSection(
    title: String,
    books: List<BookListItem>,
    caption: @Composable (BookListItem) -> String?,
    onOpen: (Long) -> Unit,
    onPlay: (Long) -> Unit,
    onSeeAll: (() -> Unit)? = null,
    onMarkFinished: ((Long) -> Unit)? = null,
    showRing: Boolean = false,
) {
    Column {
        SectionTitle(title, onSeeAll)
        LazyRow(
            contentPadding = PaddingValues(horizontal = ChapterTheme.spacing.gutter),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(books, key = { it.book.id }) { item ->
                CoverTile(item, caption(item), onOpen, onPlay, onMarkFinished, showRing)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CoverTile(
    item: BookListItem,
    caption: String?,
    onOpen: (Long) -> Unit,
    onPlay: (Long) -> Unit,
    onMarkFinished: ((Long) -> Unit)?,
    showRing: Boolean,
) {
    val colors = ChapterTheme.colors
    var menu by remember { mutableStateOf(false) }
    val book = item.book
    Column(Modifier.width(CoverSize)) {
        Box {
            BookCover(
                book.coverUri,
                book.title,
                Modifier
                    .size(CoverSize)
                    .clip(ChapterTheme.shapes.artwork)
                    .combinedClickable(onClick = { onOpen(book.id) }, onLongClick = if (onMarkFinished != null) ({ menu = true }) else null),
                shape = ChapterTheme.shapes.artwork,
            )
            PlayGlyph(item, showRing, { onPlay(book.id) }, Modifier.align(Alignment.BottomEnd).padding(4.dp))
            if (onMarkFinished != null) {
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = ChapterTheme.shapes.menu, containerColor = colors.sheet) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.home_menu_book_detail)) }, onClick = { menu = false; onOpen(book.id) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.home_menu_mark_finished)) }, onClick = { menu = false; onMarkFinished(book.id) })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(book.title, style = ChapterTheme.typography.label, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        caption?.let { Text(it, style = ChapterTheme.typography.caption, color = colors.onSurfaceMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** 32 dp play glyph on a cover, with a 3 dp progress ring for books in progress (one tap plays). */
@Composable
private fun PlayGlyph(item: BookListItem, showRing: Boolean, onPlay: () -> Unit, modifier: Modifier) {
    val label = stringResource(DesignR.string.cd_play_book, item.book.title)
    Box(
        modifier
            .size(48.dp)
            .clip(ChapterTheme.shapes.pill)
            .clickable(onClickLabel = label, onClick = onPlay)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(36.dp).clip(ChapterTheme.shapes.pill).background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
            if (showRing) ChapterProgressRing({ item.progress }, diameter = 36.dp, color = Color.White, trackColor = Color.White.copy(alpha = 0.3f))
            ChapterIconImage(ChapterIcons.Play, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun BookmarksSection(entries: List<BookmarkEntry>, onSeeAll: () -> Unit, onPlay: (BookmarkEntry) -> Unit) {
    Column {
        SectionTitle(stringResource(R.string.home_section_bookmarks), onSeeAll)
        CardGroup {
            entries.forEach { entry ->
                row {
                    val b = entry.bookmark
                    Row(
                        Modifier.fillMaxWidth().clickable { onPlay(entry) }.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BookCover(entry.book.book.coverUri, entry.book.book.title, Modifier.size(40.dp), shape = ChapterTheme.shapes.artworkSmall)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                b.title ?: b.note ?: stringResource(R.string.home_bookmark_untitled),
                                style = ChapterTheme.typography.listTitle,
                                color = ChapterTheme.colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                stringResource(R.string.home_bookmark_where, entry.book.book.title, formatClock(b.globalPositionMs)),
                                style = ChapterTheme.typography.listSubtitle,
                                color = ChapterTheme.colors.onSurfaceMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Menus and sheets ----------------

@Composable
private fun HomeMenu(onAddBooks: () -> Unit, onRescan: () -> Unit, onEdit: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TopBarAction(ChapterIcons.MoreVert, stringResource(DesignR.string.cd_more_options)) { expanded = true }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, shape = ChapterTheme.shapes.menu, containerColor = ChapterTheme.colors.sheet) {
            DropdownMenuItem(text = { Text(stringResource(R.string.home_menu_add_books)) }, onClick = { expanded = false; onAddBooks() })
            DropdownMenuItem(text = { Text(stringResource(R.string.home_menu_rescan)) }, onClick = { expanded = false; onRescan() })
            DropdownMenuItem(text = { Text(stringResource(R.string.home_menu_edit)) }, onClick = { expanded = false; onEdit() })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditHomeSheet(hidden: Set<HomeSection>, onVisible: (HomeSection, Boolean) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, shape = ChapterTheme.shapes.sheet, containerColor = ChapterTheme.colors.sheet) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(stringResource(R.string.home_edit_title), style = ChapterTheme.typography.titleSmall, color = ChapterTheme.colors.onSurface, modifier = Modifier.padding(horizontal = 24.dp))
            Text(
                stringResource(R.string.home_edit_note),
                style = ChapterTheme.typography.listSubtitle,
                color = ChapterTheme.colors.onSurfaceMuted,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            HomeSection.entries.forEach { section ->
                SwitchRow(stringResource(section.labelRes), checked = section !in hidden, onCheckedChange = { onVisible(section, it) })
            }
        }
    }
}

// ---------------- Helpers ----------------

/** Fraction (0–1) of the item with [key] inside the viewport; 0 when it is off screen. */
private fun LazyListState.visibleFraction(key: Any): Float {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.key == key } ?: return 0f
    if (item.size <= 0) return 0f
    val top = maxOf(item.offset, info.viewportStartOffset)
    val bottom = minOf(item.offset + item.size, info.viewportEndOffset)
    return ((bottom - top).toFloat() / item.size).coerceIn(0f, 1f)
}

private val HeroShape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
private val MoonShape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
private val CoverSize = 104.dp
private const val HERO_KEY = "hero"
const val HOME_LIST_TAG = "home_list"
const val HERO_TAG = "home_hero"
const val DOZED_TAG = "home_dozed"
const val HERO_ACTION_TAG = "home_hero_action"
const val HERO_SLEEP_TAG = "home_hero_sleep"

private val Greeting.labelRes: Int
    get() = when (this) {
        Greeting.MORNING -> R.string.home_greeting_morning
        Greeting.AFTERNOON -> R.string.home_greeting_afternoon
        Greeting.EVENING -> R.string.home_greeting_evening
    }

private val HeroAction.labelRes: Int
    get() = when (this) {
        HeroAction.RESUME -> R.string.home_action_resume
        HeroAction.PAUSE -> R.string.home_action_pause
        HeroAction.PLAY -> R.string.home_action_play
        HeroAction.START_AGAIN -> R.string.home_action_start_again
        HeroAction.TRY_AGAIN -> R.string.home_action_try_again
    }

private val HeroAction.icon: ChapterIcon
    get() = when (this) {
        HeroAction.PAUSE -> ChapterIcons.Pause
        HeroAction.START_AGAIN, HeroAction.TRY_AGAIN -> ChapterIcons.Replay
        else -> ChapterIcons.Play
    }

private val HomeSection.labelRes: Int
    get() = when (this) {
        HomeSection.ALSO_IN_PROGRESS -> R.string.home_section_in_progress
        HomeSection.NEXT_IN_SERIES -> R.string.home_section_series
        HomeSection.RECENTLY_ADDED -> R.string.home_section_recent
        HomeSection.RECENT_BOOKMARKS -> R.string.home_section_bookmarks
    }

package com.audio.nplayer.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.R
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

/**
 * Screen scaffold with a compact large title that collapses into a normal top bar as content
 * scrolls. Content is anchored to the top of the screen, right below the title.
 *
 * Built on M3 [LargeTopAppBar] + `exitUntilCollapsedScrollBehavior`, restyled with Chapter tokens.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LargeTitleScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onNavigateUp: (() -> Unit)? = null,
    navigationIcon: ChapterIcon = ChapterIcons.ArrowBack,
    navigationLabel: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    contentWindowInsets: WindowInsets = WindowInsets(0.dp),
    /** Kept for call-site compatibility; tab roots and pushed screens now share one title height. */
    @Suppress("UNUSED_PARAMETER") tabRoot: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior: TopAppBarScrollBehavior =
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val colors = ChapterTheme.colors

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = colors.background,
        contentColor = colors.onSurface,
        contentWindowInsets = contentWindowInsets,
        bottomBar = bottomBar,
        // Snackbars float above the system inset, the bottom bar and the mini player.
        snackbarHost = { Box(Modifier.padding(bottom = bottomContentPadding(extra = 0.dp))) { snackbarHost() } },
        topBar = {
            LargeTopAppBar(
                title = { Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { onNavigateUp?.let { NavigateUpButton(it, navigationIcon, navigationLabel) } },
                actions = actions,
                expandedHeight = ExpandedTitleHeight,
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.background,
                    scrolledContainerColor = colors.background,
                    titleContentColor = colors.onSurface,
                    navigationIconContentColor = colors.onSurface,
                    actionIconContentColor = colors.onSurface,
                ),
            )
        },
        content = content,
    )
}

/**
 * Compact expanded title: content starts right under it instead of a third of the way down the
 * screen (the earlier 32–36 % One UI "view area" pushed every list into the middle).
 */
@OptIn(ExperimentalMaterial3Api::class)
private val ExpandedTitleHeight: Dp = TopAppBarDefaults.MediumAppBarExpandedHeight

@Composable
private fun NavigateUpButton(onClick: () -> Unit, icon: ChapterIcon, label: String?) {
    IconButton(onClick = onClick) {
        ChapterIconImage(icon, contentDescription = label ?: stringResource(R.string.cd_back))
    }
}

/** Standard top-bar action button with a TalkBack label. */
@Composable
fun TopBarAction(
    icon: ChapterIcon,
    contentDescription: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick) {
        ChapterIconImage(icon, contentDescription = contentDescription)
    }
}

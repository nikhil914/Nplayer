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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.audio.nplayer.core.designsystem.R
import com.audio.nplayer.core.designsystem.icon.ChapterIcon
import com.audio.nplayer.core.designsystem.icon.ChapterIconImage
import com.audio.nplayer.core.designsystem.icon.ChapterIcons
import com.audio.nplayer.core.designsystem.theme.ChapterTheme

/** Below this window height (landscape phones) the large title starts at the M3 default size. */
private val CompactHeightThreshold = 480.dp
private val MaxExpandedHeight = 360.dp
private val MaxExpandedHeightRoot = 340.dp

/**
 * One UI–style reachability layout: a large title occupying ~40 % of the window ("view area")
 * that collapses into a normal top bar as content scrolls ("interaction area" below).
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
    /** Tab roots use the shorter 32 % title (redesign N11); pushed screens 36 %. */
    tabRoot: Boolean = false,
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
                expandedHeight = largeTitleExpandedHeight(tabRoot),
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

/** 32 % (tab roots) or 36 % of the window height, clamped; the M3 default on short windows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun largeTitleExpandedHeight(tabRoot: Boolean): Dp {
    val density = LocalDensity.current
    val windowHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    val fallback = TopAppBarDefaults.LargeAppBarExpandedHeight
    if (windowHeight < CompactHeightThreshold) return fallback
    val spacing = ChapterTheme.spacing
    val target = windowHeight * if (tabRoot) spacing.largeTitleFractionRoot else spacing.largeTitleFraction
    return target.coerceIn(fallback, if (tabRoot) MaxExpandedHeightRoot else MaxExpandedHeight)
}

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

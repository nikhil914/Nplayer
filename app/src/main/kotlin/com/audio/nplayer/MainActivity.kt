package com.audio.nplayer

import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.DisplaySettings
import com.audio.nplayer.core.model.ThemeMode
import com.audio.nplayer.ui.ChapterApp
import com.audio.nplayer.update.InAppUpdater
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val updater = InAppUpdater(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) LaunchIntents.parse(intent)?.let(viewModel::handle)
        keepResumeShortcutCurrent()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val youNeedsAttention by viewModel.youNeedsAttention.collectAsStateWithLifecycle()
            val updateReady by updater.readyToInstall.collectAsStateWithLifecycle()
            val ready = state as? MainUiState.Ready ?: return@setContent
            val dark = ready.display.isDark()
            SystemBarsEffect(dark)
            ChapterTheme(
                darkTheme = dark,
                trueBlack = ready.display.trueBlack,
                dynamicColor = ready.display.dynamicColor,
            ) {
                ChapterApp(
                    onboardingCompleted = ready.onboardingCompleted,
                    openOnLibrary = ready.display.openOnLibrary,
                    youNeedsAttention = youNeedsAttention,
                    updateReady = updateReady,
                    onInstallUpdate = updater::completeUpdate,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        LaunchIntents.parse(intent)?.let(viewModel::handle)
    }

    /** The launcher shortcut names the book that would resume. */
    private fun keepResumeShortcutCurrent() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.nowPlayingTitle.map { it?.bookTitle }.filterNotNull().distinctUntilChanged().collect {
                    LaunchIntents.updateResumeShortcut(this@MainActivity, it)
                }
            }
        }
    }

    /** Keeps status/navigation bar icon contrast in sync with the in-app theme override. */
    @Composable
    private fun SystemBarsEffect(dark: Boolean) {
        DisposableEffect(dark) {
            val style = if (dark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            }
            enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            onDispose {}
        }
    }
}

@Composable
private fun DisplaySettings.isDark(): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

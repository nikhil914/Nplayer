package com.audio.nplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.feature.library.navigation.LibraryDestination
import com.audio.nplayer.feature.library.navigation.OnboardingDestination
import com.audio.nplayer.feature.book.navigation.navigateToBook
import com.audio.nplayer.feature.player.PlayerHost
import com.audio.nplayer.navigation.ChapterNavHost

/** App shell: NavHost underneath, persistent mini player + Now Playing overlay on top. */
@Composable
fun ChapterApp(onboardingCompleted: Boolean) {
    val navController = rememberNavController()
    // Start destination is fixed for the lifetime of this composition (avoids graph rebuilds).
    val startDestination: Any = remember { if (onboardingCompleted) LibraryDestination else OnboardingDestination }
    PlayerHost(
        onOpenBook = navController::navigateToBook,
        modifier = Modifier.fillMaxSize().background(ChapterTheme.colors.background),
    ) {
        ChapterNavHost(navController = navController, startDestination = startDestination)
    }
}

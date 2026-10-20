package com.audio.nplayer

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import com.audio.nplayer.feature.library.LibraryPaneTags
import androidx.test.ext.junit.runners.AndroidJUnit4
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Smoke test: the single Activity starts and the shell renders (onboarding or library). */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class AppLaunchTest {

    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun shellRenders() {
        // Cold start on the CI emulator can take several seconds (Hilt graph, fonts, first frame).
        compose.waitUntil(30_000) {
            compose.onAllNodesWithText("Chapter", substring = true).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Library").fetchSemanticsNodes().isNotEmpty()
        }
        // Phones never get the large-screen detail pane.
        compose.onNodeWithTag(LibraryPaneTags.DETAIL).assertDoesNotExist()
    }
}

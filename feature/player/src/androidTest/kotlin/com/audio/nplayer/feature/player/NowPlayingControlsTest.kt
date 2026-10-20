package com.audio.nplayer.feature.player

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.SleepTimerState
import com.audio.nplayer.core.model.SpeedScope
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NowPlayingControlsTest {

    @get:Rule val rule = createComposeRule()

    private val calls = mutableListOf<String>()
    private val actions = NowPlayingActions(
        onPlayPause = { calls += "playPause" },
        onSkipBack = { calls += "back" },
        onSkipForward = { calls += "forward" },
        onNextChapter = { calls += "next" },
        onPreviousChapter = { calls += "previous" },
        onSpeed = { speed, scope -> calls += "speed:$speed:$scope" },
        onAddBookmark = { calls += "bookmark" },
        onRepeatChapter = { calls += "repeat:$it" },
        sleep = SleepTimerActions(
            onMinutes = { calls += "sleep:$it" },
            onEndOfChapter = { calls += "sleep:chapter" },
            onCancel = { calls += "sleep:off" },
            onExtend = { calls += "sleep:extend" },
        ),
    )

    private fun show(dark: Boolean = false, state: PlayerUiState = PreviewPlayerState) = rule.setContent {
        ChapterTheme(darkTheme = dark) { NowPlayingScreen(state, actions) }
    }

    @Test
    fun transportControlsAreLabelledAndWired() {
        show()
        rule.onNodeWithContentDescription("Pause").performClick() // preview state is playing
        rule.onNodeWithContentDescription("Rewind 30 seconds").performClick()
        rule.onNodeWithContentDescription("Forward 30 seconds").performClick()
        rule.onNodeWithContentDescription("Next chapter").performClick()
        rule.onNodeWithContentDescription("Previous chapter").performClick()
        assertEquals(listOf("playPause", "back", "forward", "next", "previous"), calls)
    }

    @Test
    fun speedSheetAppliesToThisBook() {
        show()
        rule.onNodeWithContentDescription("Playback speed 1.25×").performClick()
        rule.onNodeWithText("1.5").performClick()
        rule.onNodeWithText("This book only").performClick()
        assertEquals(listOf("speed:1.5:${SpeedScope.THIS_BOOK}"), calls)
    }

    @Test
    fun bookmarkAndRepeatChapter() {
        show(dark = true)
        rule.onNodeWithContentDescription("Add bookmark. Long press to add with a note.").performClick()
        rule.onNodeWithContentDescription("More options").performClick()
        rule.onNodeWithText("Repeat chapter").performClick()
        assertEquals(listOf("bookmark", "repeat:true"), calls)
    }

    @Test
    fun currentChapterAndChaptersSheet() {
        show()
        rule.onNodeWithText("The Storm").assertIsDisplayed()
        rule.onNodeWithContentDescription("Chapters and bookmarks").performClick()
        // Rows merge their text into one TalkBack label ("Chapter 4 of 4, Landfall, 30:00").
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithContentDescription("Landfall", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithContentDescription("Chapter 4 of 4, Landfall", substring = true).assertExists()
        rule.onNodeWithText("Bookmarks").assertExists()
    }

    @Test
    fun sleepTimerSheetStartsPresetAndEndOfChapter() {
        show()
        rule.onNodeWithContentDescription("Sleep timer").performClick()
        rule.onNodeWithText("15 min").performClick()
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Sleep timer").performClick()
        rule.onNodeWithText("End of chapter").performClick()
        assertEquals(listOf("sleep:15", "sleep:chapter"), calls)
    }

    @Test
    fun runningSleepTimerShowsRemainingAndCanBeTurnedOff() {
        val running = SleepTimerState.Countdown(totalMs = 900_000, remainingMs = 754_000, atElapsedMs = 0, running = false)
        show(state = PreviewPlayerState.copy(sleepTimer = running))
        rule.onNodeWithContentDescription("Sleep timer, 12:34").performClick()
        rule.onNodeWithText("Restart").assertIsDisplayed()
        rule.onNodeWithText("Turn off").performClick()
        assertEquals(listOf("sleep:off"), calls)
    }

    @Test
    fun skipButtonsFollowTheConfiguredInterval() {
        show(state = PreviewPlayerState.copy(skipBackMs = 10_000, skipForwardMs = 45_000))
        rule.onNodeWithContentDescription("Rewind 10 seconds").performClick()
        rule.onNodeWithContentDescription("Forward 45 seconds").performClick()
        assertEquals(listOf("back", "forward"), calls)
    }
}

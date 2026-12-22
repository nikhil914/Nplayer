package com.audio.nplayer.feature.player

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import com.audio.nplayer.core.model.FinishSummary
import com.audio.nplayer.core.model.HistoryPoint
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
        onSeekBy = { calls += "seekBy:$it" },
        onSpeed = { speed, scope -> calls += "speed:$speed:$scope" },
        onAddBookmark = { calls += "bookmark" },
        onRepeatChapter = { calls += "repeat:$it" },
        sound = SoundActions(
            onSkipSilence = { calls += "silence:$it" },
            onMono = { calls += "mono:$it" },
            onVoiceBoost = { calls += "boost:$it" },
        ),
        sleep = SleepTimerActions(
            onMinutes = { calls += "sleep:$it" },
            onEndOfChapter = { calls += "sleep:chapter" },
            onCancel = { calls += "sleep:off" },
            onExtend = { calls += "sleep:extend" },
            onAddMinutes = { calls += "sleep:add" },
        ),
        onRate = { calls += "rate:$it" },
        onSeek = { calls += "seek:$it" },
        onRestart = { calls += "restart" },
    )

    private fun show(dark: Boolean = false, state: PlayerUiState = PreviewPlayerState, fontScale: Float? = null) = rule.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale ?: density.fontScale)) {
            ChapterTheme(darkTheme = dark) { NowPlayingScreen(state, actions) }
        }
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
    fun speedPopoverAppliesToThisBook() {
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

    @Test
    fun longPressSkipJumpsTwoMinutes() {
        show()
        rule.onNodeWithContentDescription("Rewind 30 seconds").performTouchInput { longClick() }
        rule.onNodeWithContentDescription("Forward 30 seconds").performTouchInput { longClick() }
        assertEquals(listOf("seekBy:-120000", "seekBy:120000"), calls)
    }

    @Test
    fun longPressSpeedTogglesToOneX() {
        show() // preview book plays at 1.25×
        rule.onNodeWithContentDescription("Playback speed 1.25×").performTouchInput { longClick() }
        assertEquals(listOf("speed:1.0:${SpeedScope.THIS_BOOK}"), calls)
        rule.onNodeWithText("Speed 1×").assertExists()
    }

    @Test
    fun soundSheetTogglesInOneTap() {
        show()
        rule.onNodeWithContentDescription("Sound", substring = true).performClick()
        rule.onNodeWithText("Mono audio").performClick()
        rule.onNodeWithText("+6 dB").performClick()
        assertEquals(listOf("mono:true", "boost:6"), calls)
    }

    @Test
    fun bookmarkShowsUndoPillWithAddNote() {
        show()
        rule.onNodeWithContentDescription("Add bookmark. Long press to add with a note.").performClick()
        rule.onNodeWithText("Bookmark added at 1:00:00").assertExists()
        rule.onNodeWithText("Add note").assertExists()
    }

    @Test
    fun gesturesHaveTalkBackActions() {
        show()
        val hasActions = SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)
        rule.onNodeWithContentDescription("Playback position").assert(hasActions)
        rule.onNodeWithContentDescription("Rewind 30 seconds").assert(hasActions)
        rule.onNodeWithContentDescription("Playback speed 1.25×").assert(hasActions)
        rule.onNodeWithContentDescription("Sleep timer").assert(hasActions)
        rule.onNodeWithContentDescription("Add bookmark. Long press to add with a note.").assert(hasActions)
        rule.onNodeWithContentDescription("Chapters and bookmarks").assert(hasActions)
    }

    private val lastMinute = SleepTimerState.Countdown(totalMs = 900_000, remainingMs = 42_000, atElapsedMs = 0, running = true)

    @Test
    fun lastMinuteOfTheSleepTimerOffersTenMore() {
        show(state = PreviewPlayerState.copy(sleepTimer = lastMinute.copy(atElapsedMs = android.os.SystemClock.elapsedRealtime())))
        rule.onNodeWithContentDescription("Add 10 minutes").performClick()
        assertEquals(listOf("sleep:add"), calls)
    }

    @Test
    fun tenMoreMinutesFitsAtDoubleFont() {
        show(state = PreviewPlayerState.copy(sleepTimer = lastMinute.copy(atElapsedMs = android.os.SystemClock.elapsedRealtime())), fontScale = 2f)
        rule.onNodeWithContentDescription("Add 10 minutes").assertIsDisplayed()
        rule.onNodeWithContentDescription("Pause").assertIsDisplayed()
        rule.onNodeWithContentDescription("Sound", substring = true).assertIsDisplayed()
    }

    @Test
    fun positionHistoryGoesBackToAPlace() {
        show(state = PreviewPlayerState.copy(history = listOf(HistoryPoint(HistoryPoint.Kind.STOPPED, 600_000, 0), HistoryPoint(HistoryPoint.Kind.JUMPED_FROM, 3_600_000, 0))))
        rule.onNodeWithContentDescription("More options").performClick()
        rule.onNodeWithText("Position history").performClick()
        rule.waitUntil(timeoutMillis = 5_000) { rule.onAllNodesWithText("10:00", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("10:00 · Departure").performClick() // the place playing now (1:00:00) isn't listed
        assertEquals(listOf("seek:600000"), calls)
    }

    @Test
    fun finishedBookShowsTimeRatingAndStartAgain() {
        val ended = PreviewPlayerState.nowPlaying!!.copy(isEnded = true, isPlaying = false)
        show(state = PreviewPlayerState.copy(nowPlaying = ended, rating = 4, finish = FinishSummary(0, 11 * 3_600_000L, days = 9, timesFinished = 1)))
        rule.onNodeWithText("over 9 days", substring = true).assertExists()
        rule.onNodeWithContentDescription("5 stars").performScrollTo().performClick()
        rule.onNodeWithContentDescription("4 stars").performScrollTo().performClick() // the current rating: clears it
        rule.onNodeWithText("Share").assertExists()
        rule.onNodeWithText("Start again").performScrollTo().performClick()
        assertEquals(listOf("rate:5", "rate:null", "restart"), calls)
    }

    /** Exit check for Phase 2: nothing off-screen at 200 % font (CI emulator is 320 × 640 dp). */
    @Test
    fun everyControlFitsAtDoubleFont() {
        show(fontScale = 2f)
        listOf(
            "Collapse player", "More options", "Pause", "Rewind 30 seconds", "Forward 30 seconds",
            "Previous chapter", "Next chapter", "Playback speed 1.25×", "Sleep timer",
            "Add bookmark. Long press to add with a note.", "Chapters and bookmarks", "Playback position",
        ).forEach { rule.onNodeWithContentDescription(it).assertIsDisplayed() }
        rule.onNodeWithContentDescription("Sound", substring = true).assertIsDisplayed()
    }
}

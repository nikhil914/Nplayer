package com.audio.nplayer.feature.settings

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.audio.nplayer.core.designsystem.theme.ChapterTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {

    @get:Rule val rule = createComposeRule()

    private val calls = mutableListOf<String>()

    /** Lower groups aren't composed until the list scrolls to them. */
    private fun scrollTo(text: String) = rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text)).let { rule.onNodeWithText(text) }

    private fun show(state: SettingsUiState = SettingsUiState()) = rule.setContent {
        ChapterTheme {
            SettingsScreen(
                state = state,
                navigation = SettingsNavigation(onOpenManageTabs = { calls += "tabs" }),
                callbacks = SettingsCallbacks(
                    onSkipBack = { calls += "back:$it" },
                    onAutoRewind = { calls += "rewind:$it" },
                    onSleepDefault = { calls += "sleep:$it" },
                    onSleepShake = { calls += "shake:$it" },
                    onSkipSilence = { calls += "silence:$it" },
                    onVoiceBoost = { calls += "boost:$it" },
                ),
            )
        }
    }

    @Test
    fun playbackChoicesApplyFromDialogs() {
        show()
        scrollTo("Skip back").performClick()
        rule.onNodeWithText("10 seconds").performClick()
        scrollTo("Auto-rewind").performClick()
        rule.onNodeWithText("Always 15 s").performClick()
        assertEquals(listOf("back:10000", "rewind:FIXED_15"), calls)
    }

    @Test
    fun sleepTimerSettings() {
        show()
        scrollTo("Default duration").performClick()
        rule.onNodeWithText("45 minutes").performClick()
        scrollTo("Shake to extend").assertIsOn().performClick()
        assertEquals(listOf("sleep:45", "shake:false"), calls)
    }

    @Test
    fun soundSettings() {
        show()
        scrollTo("Skip silence").assertIsOff().performClick()
        scrollTo("Voice boost").performClick()
        rule.onNodeWithText("+6 dB").performClick()
        assertEquals(listOf("silence:true", "boost:6"), calls)
    }

    @Test
    fun fadeSwitchReflectsState() {
        show(SettingsUiState(sleep = com.audio.nplayer.core.model.SleepSettings(fadeOut = false)))
        scrollTo("Fade out").assertIsOff()
    }

    @Test
    fun manageTabsOpens() {
        show()
        scrollTo("Manage tabs").performClick()
        assertEquals(listOf("tabs"), calls)
    }
}

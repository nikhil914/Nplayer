package com.audio.nplayer

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.audio.nplayer.ui.adaptive.TwoPanePolicy
import com.audio.nplayer.ui.adaptive.rememberUseTwoPane
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The CI emulator is a phone: the real window must resolve to the single-pane layout. */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class PhoneLayoutTest {

    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val rule = createComposeRule()

    @Test
    fun phoneWindowIsSinglePane() {
        var twoPane: Boolean? = null
        var widthDp = 0f
        var heightDp = 0f
        rule.setContent {
            val size = LocalWindowInfo.current.containerSize
            with(LocalDensity.current) {
                widthDp = size.width.toDp().value
                heightDp = size.height.toDp().value
            }
            twoPane = rememberUseTwoPane()
        }
        rule.waitForIdle()
        assertEquals("window $widthDp x $heightDp dp", TwoPanePolicy.useTwoPane(widthDp, heightDp), twoPane)
        assertFalse("phone-size window ($widthDp x $heightDp dp) must be single pane", twoPane!!)
    }
}

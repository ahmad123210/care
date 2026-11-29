package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.ui.components.SosCountdownButton
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CareUiComponentsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `sos waits for the countdown before sending`() {
        var sent = 0
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            MyApplicationTheme { SosCountdownButton(label = "SOS", hint = "", onSend = { sent++ }) }
        }
        composeTestRule.onNodeWithTag("sos_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(1_500)
        assertEquals("must not send during the countdown", 0, sent)
        composeTestRule.mainClock.advanceTimeBy(2_500)
        assertEquals(1, sent)
    }

    @Test
    fun `second tap cancels the sos`() {
        var sent = 0
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            MyApplicationTheme { SosCountdownButton(label = "SOS", hint = "", onSend = { sent++ }) }
        }
        composeTestRule.onNodeWithTag("sos_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(1_000)
        composeTestRule.onNodeWithTag("sos_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(5_000)
        assertEquals(0, sent)
    }
}

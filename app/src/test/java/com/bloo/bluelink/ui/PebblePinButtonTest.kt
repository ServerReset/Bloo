package com.bloo.bluelink.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.bloo.uicommon.LocalPebblePin
import com.bloo.uicommon.PebblePin
import com.bloo.uicommon.PebbleShell
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class PebblePinButtonTest {
    @get:Rule val rule = createComposeRule()

    private var taps = 0

    private fun card(expanded: Boolean, pinned: Boolean, forced: Boolean = false) = rule.setContent {
        MaterialTheme {
            CompositionLocalProvider(LocalPebblePin provides PebblePin(pinned, "Pin it") { taps++ }) {
                PebbleShell(expanded = expanded, onToggle = {}, icon = Icons.Filled.Star, title = "Charge", forceExpanded = forced) { Text("body") }
            }
        }
    }

    @Test fun anOpenCardHasTheButtonAndItPins() {
        card(expanded = true, pinned = false)
        rule.onNodeWithContentDescription("Pin it").performClick()
        assertEquals(1, taps)
    }

    @Test fun aClosedCardDoesNot() {
        card(expanded = false, pinned = false)
        rule.onAllNodesWithContentDescription("Pin it").assertCountEquals(0)
    }

    @Test fun thePinnedCardKeepsItThoughItCannotClose() {
        card(expanded = true, pinned = true, forced = true)
        rule.onNodeWithContentDescription("Pin it").performClick()
        assertEquals(1, taps)
    }
}

package com.bloo.bluelink.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

/** A card is pinned by swiping it toward the car's column (the start) and unpinned by swiping it away; both mirror right to left. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class PinSwipeTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var commits = 0

    private fun card(pinned: Boolean, direction: LayoutDirection) {
        val flight = PinFlight().apply {
            pinnedFixed = Rect(0f, 0f, 200f, 1f)
            stackFixed = Rect(0f, 0f, 200f, 400f)
        }
        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalLayoutDirection provides direction, LocalPinFlight provides flight) {
                    PinFlightHost(flight) {
                        val swipe = rememberPinSwipe(pinned, "Pin") { commits++ }!!
                        Box(Modifier.size(200.dp, 60.dp).then(swipe.card).then(swipe.handle).testTag("card"))
                    }
                }
            }
        }
    }

    private fun swipe(left: Boolean): Int {
        composeRule.onNodeWithTag("card").performTouchInput { if (left) swipeLeft(durationMillis = 100) else swipeRight(durationMillis = 100) }
        composeRule.waitForIdle()
        return commits
    }

    @Test fun pinsTowardTheStartOnly() {
        card(pinned = false, LayoutDirection.Ltr)
        assertEquals(0, swipe(left = false))
        assertEquals(1, swipe(left = true))
    }

    @Test fun unpinsAwayFromTheStartOnly() {
        card(pinned = true, LayoutDirection.Ltr)
        assertEquals(0, swipe(left = true))
        assertEquals(1, swipe(left = false))
    }

    @Test fun mirrorsRightToLeft() {
        card(pinned = false, LayoutDirection.Rtl)
        assertEquals(0, swipe(left = true))
        assertEquals(1, swipe(left = false))
    }
}

package com.bloo.bluelink.testing

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.ui.AppViewModel
import com.bloo.bluelink.ui.BlooApp
import com.bloo.bluelink.ui.BlooTheme
import com.bloo.bluelink.ui.DebugSampleGarage
import com.bloo.bluelink.ui.ThemeMode
import com.bloo.bluelink.ui.strings.StringsEn
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

/**
 * The whole app with a car open to two columns: a card picked up by its header from the stack and put down under the controls is pinned,
 * and picked up from there and put down in the stack it is unpinned again. Driven by touch, as a finger would.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w853dp-h720dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PinCarryAppTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun advance(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS)
    }

    private fun settle(ms: Long) {
        var left = ms
        while (left > 0) {
            advance(50)
            Thread.sleep(2)
            left -= 50
        }
    }

    /** Where the first [label] on screen is, in the window. */
    private fun where(label: String): Offset {
        // The stack fills a card a frame after the view opens: wait for it rather than for a fixed time.
        repeat(100) {
            rule.onAllNodes(hasText(label)).fetchSemanticsNodes().firstOrNull { it.boundsInRoot.width > 0f }?.let { return it.boundsInRoot.center }
            settle(100)
        }
        error("no '$label' on screen")
    }

    private fun carry(from: Offset, to: Offset) {
        rule.onRoot().performTouchInput { down(from) }
        settle(800)
        rule.onRoot().performTouchInput { moveTo((from + to) / 2f) }
        settle(300)
        rule.onRoot().performTouchInput { moveTo(to) }
        settle(600)
        rule.onRoot().performTouchInput { up() }
        settle(2_000)
    }

    @Test fun aCardCarriedToTheCarColumnPinsAndCarriedBackUnpins() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        DebugSampleGarage.set(app, garage = true, lock = false, full = true)
        org.robolectric.Shadows.shadowOf(app).grantPermissions("android.permission.POST_NOTIFICATIONS")
        lateinit var vm: AppViewModel
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { vm = AppViewModel(app) }
        rule.setContent { BlooTheme(themeMode = ThemeMode.DARK) { BlooApp(vm) } }
        settle(3_000)
        rule.runOnUiThread {
            rule.onAllNodes(hasContentDescription(StringsEn.fullScreenDesc)).fetchSemanticsNodes()
                .filter { it.boundsInRoot.width > 0f }.minBy { it.boundsInRoot.left }
                .config[SemanticsActions.OnClick].action!!.invoke()
        }
        settle(2_500)
        val vin = vm.vehicles.value.first().vin
        assertEquals(null, vm.hotspotSections.value[vin])

        // Pick Climate up from the stack on the right and put it down under the controls on the left.
        val climate = where("Climate")
        carry(climate, Offset(200f, 520f))
        assertEquals("climate", vm.hotspotSections.value[vin], "the card carried to the car's column is pinned")

        // Pick it up from there and put it down at the top of the stack: unpinned, and first in the stack.
        val pinned = where("Climate")
        kotlin.test.assertTrue(pinned.x < 426f, "the pinned card is in the car's column: $pinned")
        carry(pinned, Offset(640f, 40f))
        assertEquals(null, vm.hotspotSections.value[vin], "carried back to the stack it is unpinned")
        val stacked = where("Climate")
        kotlin.test.assertTrue(stacked.x > 426f, "it is in the stack again: $stacked")
        kotlin.test.assertTrue(stacked.y < where("Charge").y, "and where it was put down, above Charge")
    }
}

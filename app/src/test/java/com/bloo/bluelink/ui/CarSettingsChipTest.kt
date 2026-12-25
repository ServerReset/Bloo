package com.bloo.bluelink.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.ui.strings.StringsEn
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The header's Car settings chip goes to the Settings page of the wrapping pager, not to another car. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-mdpi")
class CarSettingsChipTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun chipOpensSettingsAndKeepsTheSelectedCar() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        DebugSampleGarage.set(app, garage = true, lock = false, full = true)
        lateinit var vm: AppViewModel
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { vm = AppViewModel(app) }
        rule.setContent { BlooTheme { BlooApp(vm) } }
        settle(3_000)
        val before = vm.currentIndex.value
        val chips = rule.onAllNodesWithContentDescription(StringsEn.carSettingsTitle)
        val shown = chips.fetchSemanticsNodes().indices.first { chips[it].isDisplayed() }
        chips[shown].performClick()
        settle(3_000)
        assertTrue(vm.onSettingsPageSlot.value, "the pager should be on the Settings page")
        assertEquals(before, vm.currentIndex.value)
    }

    private fun settle(ms: Long) {
        repeat((ms / 100).toInt()) {
            rule.mainClock.advanceTimeBy(100)
            org.robolectric.shadows.ShadowLooper.idleMainLooper(100, java.util.concurrent.TimeUnit.MILLISECONDS)
            Thread.sleep(5)
        }
    }
}

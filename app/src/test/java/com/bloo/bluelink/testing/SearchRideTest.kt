package com.bloo.bluelink.testing

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.ui.AppViewModel
import com.bloo.bluelink.ui.BlooApp
import com.bloo.bluelink.ui.BlooTheme
import com.bloo.bluelink.ui.DebugSampleGarage
import com.bloo.bluelink.ui.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w853dp-h720dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SearchRideTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun advance(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS)
    }

    private fun settle(ms: Long) { var l = ms; while (l > 0) { advance(50); Thread.sleep(2); l -= 50 } }

    /** The search element's middle. */
    private fun search(): Float =
        rule.onAllNodes(androidx.compose.ui.test.hasTestTag("search"), useUnmergedTree = true).fetchSemanticsNodes()
            .firstOrNull()?.let { it.positionInRoot.x + it.size.width / 2f } ?: -1f

    /** [frames] frames of the search element's middle. */
    private fun track(frames: Int): List<Float> = List(frames) { advance(16); search() }

    private fun biggestStep(path: List<Float>): Float = path.zipWithNext { a, b -> kotlin.math.abs(b - a) }.max()

    @Test fun theBarGoesStraightToItsCornerAndNeverSnaps() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        DebugSampleGarage.set(app, garage = true, lock = false, full = true)
        lateinit var vm: AppViewModel
        var width by mutableStateOf(853)
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { vm = AppViewModel(app) }
        rule.setContent {
            val real = androidx.compose.ui.platform.LocalWindowInfo.current
            val px = with(androidx.compose.ui.platform.LocalDensity.current) { width.dp.roundToPx() }
            val window = object : androidx.compose.ui.platform.WindowInfo {
                override val isWindowFocused get() = true
                override val containerSize get() = androidx.compose.ui.unit.IntSize(px, real.containerSize.height)
            }
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalWindowInfo provides window) {
                Box(Modifier.requiredSize(width.dp, 720.dp)) { BlooTheme(themeMode = ThemeMode.DARK) { BlooApp(vm) } }
            }
        }
        settle(3_000)
        val corner = search()
        rule.onRoot().performTouchInput { swipe(Offset(700f, 400f), Offset(150f, 400f), 250) }
        settle(1_500)
        val beside = search()
        org.junit.Assert.assertTrue("Settings' pill is not on screen", vm.onSettingsPageSlot.value && beside < corner - 100f)

        // Losing the second column and getting it back.
        width = 420
        val shrunk = listOf(beside) + track(70)
        width = 853
        val widened = listOf(shrunk.last()) + track(70)
        org.junit.Assert.assertTrue("snaps shrinking: $shrunk", biggestStep(shrunk) < 40f)
        org.junit.Assert.assertTrue("snaps widening: $widened", biggestStep(widened) < 40f)

        // Leaving Settings with the finger held: straight toward the corner, no turning back toward the middle.
        val start = search()
        rule.onRoot().performTouchInput { down(Offset(650f, 100f)) }
        val held = listOf(start) + List(30) {
            rule.onRoot().performTouchInput { moveBy(Offset(9f, 0f)) }
            advance(16)
            search()
        }
        org.junit.Assert.assertTrue("heads back toward the middle: $held", held.zipWithNext().all { (a, b) -> b > a - 2f })
        org.junit.Assert.assertTrue("does not follow the finger: $held", held.last() > start + 150f)
        rule.onRoot().performTouchInput { up() }
        val released = listOf(held.last()) + track(70)
        org.junit.Assert.assertTrue("detours on release: $released", released.all { it > held.last() - 5f && it < corner + 20f })
        org.junit.Assert.assertEquals(corner, released.last(), 2f)
    }
}

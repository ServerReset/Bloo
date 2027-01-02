package com.bloo.bluelink.testing

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w853dp-h720dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CollapseSmoothTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun advance(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS)
    }

    private fun settle(ms: Long) { var l = ms; while (l > 0) { advance(50); Thread.sleep(2); l -= 50 } }

    private fun cardTop(): Float =
        rule.onAllNodes(hasText("Charge"), useUnmergedTree = true).fetchSemanticsNodes().first().positionInRoot.y

    private fun full(desc: String) {
        rule.runOnUiThread {
            rule.onAllNodes(hasContentDescription(desc)).fetchSemanticsNodes().filter { it.boundsInRoot.width > 0f }
                .minBy { it.boundsInRoot.left }.config[SemanticsActions.OnClick].action!!.invoke()
        }
    }

    /** Opens the first car to two columns, scrolls the cards well down, closes it, and follows the first card frame by frame. */
    @Test fun closingWithTheCardsScrolledEndsWhereTheMotionWasGoingWithNoJump() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        DebugSampleGarage.set(app, garage = true, lock = false, full = true)
        lateinit var vm: AppViewModel
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread { vm = AppViewModel(app) }
        rule.setContent { BlooTheme(themeMode = ThemeMode.DARK) { BlooApp(vm) } }
        settle(3_000)
        full(StringsEn.fullScreenDesc)
        settle(2_500)
        repeat(3) {
            rule.onRoot().performTouchInput { swipe(Offset(640f, 650f), Offset(640f, 150f), 300) }
            settle(800)
        }
        full(StringsEn.exitFullScreenDesc)
        var last = cardTop()
        var worst = 0f
        repeat(80) {
            advance(16)
            val now = cardTop()
            worst = maxOf(worst, kotlin.math.abs(now - last))
            last = now
        }
        // The motion's own fastest frame is about 40 px; a hand-over counted twice showed as one 84 px snap on the last frame.
        kotlin.test.assertTrue(worst < 60f, "a card jumps $worst px in one frame while closing")
    }
}

package com.bloo.uicommon

import androidx.activity.ComponentActivity
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.roundToInt
import kotlin.test.assertTrue

/**
 * Keyboard focus on the shared button core: the app indication (NoTapHighlight) draws a ring in
 * the content colour around a focused control, which is the only way a keyboard user on a
 * desktop/Chromebook window can see where Tab navigation has landed. This pins that the ring
 * actually appears for MorphButtonCore (the standard button behind DsButton) and clears again.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MorphButtonFocusTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test fun keyboardFocusDrawsRingAndClearingRemovesIt() {
        val container = Color(0xFF33415E)
        val source = MutableInteractionSource()
        composeRule.setContent {
            // The production indication (Screens.kt provides it app-wide): a focus ring, not the
            // stock ripple wash this test would otherwise get.
            CompositionLocalProvider(LocalIndication provides NoTapHighlight) {
                MorphButtonCore(
                    onClick = {},
                    containerColor = container,
                    activeContainerColor = container,
                    modifier = Modifier.padding(48.dp),
                    interactionSource = source,
                ) { Text("Focus me") }
            }
        }
        composeRule.mainClock.autoAdvance = false
        fun settle() {
            repeat(120) { composeRule.mainClock.advanceTimeByFrame() }
            composeRule.waitForIdle()
        }
        settle()
        val boundsPx = composeRule.onNodeWithText("Focus me").fetchSemanticsNode().layoutInfo.coordinates.boundsInRoot()
        val rootBounds = composeRule.onRoot().fetchSemanticsNode().layoutInfo.coordinates.boundsInRoot()
        fun ringLuminance(): Double {
            val bmp = composeRule.onRoot().captureToImage().asAndroidBitmap()
            val scaleX = bmp.width / rootBounds.width.coerceAtLeast(1f)
            val scaleY = bmp.height / rootBounds.height.coerceAtLeast(1f)
            val cx = (boundsPx.center.x * scaleX).roundToInt()
            val topY = (boundsPx.top * scaleY).roundToInt()
            // Minimum over the pill's top-edge band: the ring stroke (BlooSize.RingStroke, 2dp)
            // hugs the edge, but its exact pixel rows depend on rounding — the darkest pixel in
            // the band is the ring when present, plain fill when not. The band sits in the pill's
            // top padding, clear of the label glyphs.
            var min = Double.MAX_VALUE
            for (dx in -2..2) {
                for (dy in -2..8) {
                    val xi = (cx + dx).coerceIn(0, bmp.width - 1)
                    val yi = (topY + dy).coerceIn(0, bmp.height - 1)
                    val c = bmp.getPixel(xi, yi)
                    val lum = 0.299 * android.graphics.Color.red(c) + 0.587 * android.graphics.Color.green(c) + 0.114 * android.graphics.Color.blue(c)
                    if (lum < min) min = lum
                }
            }
            return min
        }
        val before = ringLuminance()

        // The exact signal Tab traversal delivers: a Focus interaction on the clickable's own
        // interaction source (the semantics Focused property comes from the platform focus
        // system, which Robolectric's window does not drive — the ring rendering is ours to pin).
        var focus: FocusInteraction.Focus? = null
        composeRule.runOnIdle {
            val f = FocusInteraction.Focus()
            focus = f
            kotlinx.coroutines.runBlocking { source.emit(f) }
        }
        settle()
        val focused = ringLuminance()
        assertTrue(focused < before - 8.0, "focus ring should darken the pill edge: before=$before focused=$focused")

        composeRule.runOnIdle {
            kotlinx.coroutines.runBlocking { source.emit(FocusInteraction.Unfocus(focus!!)) }
        }
        settle()
        val cleared = ringLuminance()
        assertTrue(kotlin.math.abs(cleared - before) < 4.0, "clearing focus should remove the ring: before=$before cleared=$cleared")
    }
}

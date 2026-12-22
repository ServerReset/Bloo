package com.bloo.uicommon

import android.view.MotionEvent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.activity.ComponentActivity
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
 * The desktop pointer-hover affordance on the shared button core, end to end: a real
 * TOOL_TYPE_MOUSE hover-enter/move sequence dispatched into the hierarchy must lighten the
 * button fill by [BlooAlpha.HoverTint] toward white, and moving away must restore it.
 * (No mouse device exists on the lab Pixel or the headless emulators, so this runs under
 * Robolectric's native graphics instead — see MorphChrome's hover branch.)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class MorphButtonHoverTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun mouseEvent(action: Int, x: Float, y: Float): MotionEvent {
        val props = arrayOf(MotionEvent.PointerProperties().apply { toolType = MotionEvent.TOOL_TYPE_MOUSE })
        val coords = arrayOf(MotionEvent.PointerCoords().apply { this.x = x; this.y = y })
        val now = android.os.SystemClock.uptimeMillis()
        return MotionEvent.obtain(now, now, action, 1, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
    }

    @Test fun mouseHoverLightensFillAndExitRestores() {
        val container = Color(0xFF33415E)
        composeRule.setContent {
            MorphButtonCore(
                onClick = {},
                containerColor = container,
                activeContainerColor = container,
                modifier = Modifier.padding(48.dp),
            ) { Text("Hover me") }
        }
        composeRule.mainClock.autoAdvance = false
        val node = composeRule.onNodeWithText("Hover me").fetchSemanticsNode()
        val boundsPx = node.layoutInfo.coordinates.boundsInRoot()
        // Samples inside the pill's padding on both sides of the label (the semantics node is
        // the merged button, so its bounds are the pill's; 6px in from each edge is padding,
        // clear of the glyphs).
        val sampleY = boundsPx.center.y
        val sampleXs = floatArrayOf(boundsPx.left + 6f, boundsPx.right - 6f)
        val centerX = boundsPx.center.x
        val centerY = sampleY
        val rootBounds = composeRule.onRoot().fetchSemanticsNode().layoutInfo.coordinates.boundsInRoot()
        var lastSampleInfo = ""
        fun sampledLuminance(): Double {
            val bmp = composeRule.onRoot().captureToImage().asAndroidBitmap()
            val scaleX = bmp.width / rootBounds.width.coerceAtLeast(1f)
            val scaleY = bmp.height / rootBounds.height.coerceAtLeast(1f)
            val yi = (sampleY * scaleY).roundToInt().coerceIn(0, bmp.height - 1)
            val lums = sampleXs.map { sx ->
                val xi = (sx * scaleX).roundToInt().coerceIn(0, bmp.width - 1)
                val c = bmp.getPixel(xi, yi)
                lastSampleInfo = "bmp=${bmp.width}x${bmp.height} root=${rootBounds.width}x${rootBounds.height} x=$xi y=$yi rgb=${android.graphics.Color.red(c)},${android.graphics.Color.green(c)},${android.graphics.Color.blue(c)}"
                0.299 * android.graphics.Color.red(c) + 0.587 * android.graphics.Color.green(c) + 0.114 * android.graphics.Color.blue(c)
            }
            return lums.average()
        }
        fun settle() {
            repeat(120) { composeRule.mainClock.advanceTimeByFrame() }
            composeRule.waitForIdle()
        }
        settle()
        val before = sampledLuminance()

        // Dispatch onto the AndroidComposeView itself: semantics coordinates are in its layout
        // space, and the decorView-level dispatch does not reliably route hover events down.
        fun findComposeView(view: android.view.View): android.view.View? {
            if (view.javaClass.name.contains("AndroidComposeView")) return view
            if (view is android.view.ViewGroup) {
                for (i in 0 until view.childCount) {
                    findComposeView(view.getChildAt(i))?.let { return it }
                }
            }
            return null
        }
        val composeView = findComposeView(composeRule.activity.window.decorView)
            ?: error("AndroidComposeView not found in decor hierarchy")
        fun dispatchHover(action: Int, x: Float, y: Float) {
            composeView.dispatchTouchEvent(mouseEvent(action, x, y))
        }
        dispatchHover(MotionEvent.ACTION_HOVER_ENTER, centerX, centerY)
        dispatchHover(MotionEvent.ACTION_HOVER_MOVE, centerX, centerY)
        settle()
        val hovered = sampledLuminance()
        assertTrue(hovered > before + 5.0, "hover should lighten fill: before=$before hovered=$hovered ($lastSampleInfo)")

        dispatchHover(MotionEvent.ACTION_HOVER_EXIT, centerX, centerY)
        dispatchHover(MotionEvent.ACTION_HOVER_MOVE, 2f, 2f)
        settle()
        val exited = sampledLuminance()
        assertTrue(kotlin.math.abs(exited - before) < 4.0, "exit should restore fill: before=$before exited=$exited")
    }
}

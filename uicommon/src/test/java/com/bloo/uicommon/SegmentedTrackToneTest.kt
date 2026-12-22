package com.bloo.uicommon

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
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
import kotlin.test.assertEquals

/**
 * The segmented control's track tone must be the normal slider's inactive track tone
 * (AnimatedSlider's inactiveColor default, surfaceContainerHighest): the highlight gradient
 * blends over the track, so a darker track base (the old buttonContainer lerp) rendered the
 * chosen pill a visibly deeper tone than the slider's fill over its own track.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class SegmentedTrackToneTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test fun unselectedSegmentSitsOnSliderTrackTone() {
        var trackTone = 0
        composeRule.setContent {
            MaterialTheme {
                trackTone = MaterialTheme.colorScheme.surfaceContainerHighest.toArgb()
                DsSegmented(
                    options = segmentsOf("a" to "Alpha", "b" to "Beta"),
                    selectedKey = "b",
                    onSelect = {},
                    modifier = Modifier.padding(48.dp),
                )
            }
        }
        composeRule.mainClock.autoAdvance = false
        repeat(120) { composeRule.mainClock.advanceTimeByFrame() }
        composeRule.waitForIdle()
        val boundsPx = composeRule.onNodeWithText("Alpha").fetchSemanticsNode().layoutInfo.coordinates.boundsInRoot()
        val rootBounds = composeRule.onRoot().fetchSemanticsNode().layoutInfo.coordinates.boundsInRoot()
        val bmp = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val scaleX = bmp.width / rootBounds.width.coerceAtLeast(1f)
        val scaleY = bmp.height / rootBounds.height.coerceAtLeast(1f)
        // Top padding of the unselected segment, clear of the glyphs and of the highlight.
        val xi = (boundsPx.center.x * scaleX).roundToInt().coerceIn(0, bmp.width - 1)
        val yi = (boundsPx.top * scaleY).roundToInt().coerceIn(0, bmp.height - 1)
        assertEquals(trackTone, bmp.getPixel(xi, yi), "unselected segment track should be the slider inactive tone")
    }
}

package com.bloo.bluelink.wear

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the watch face hub - the watch's main readout - for its resting states at the round
 * 384 px screen and compares each with a committed golden, so its fit and bidi work can regress
 * silently no more. The Compose test rule gives the hub's press animation a real frame clock.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w384dp-h384dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WearFaceHubRenderTest {
    @get:Rule
    val rule = createComposeRule()

    private fun render(
        name: String,
        value: String,
        caption: String,
        state: String = "",
        rtl: Boolean = false,
    ) {
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        WearFaceHub(
                            value = value,
                            caption = caption,
                            tint = Color(0xFF8AB4F8),
                            size = 192.dp,
                            state = state,
                        )
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(300)
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        GoldenImages.check(name, bitmap, File("src/test/resources/wear-golden"))
    }

    @Test
    fun rendersTheIdleHub() = render("hub_idle", value = "72%", caption = "My Car")

    @Test
    fun rendersTheChargingHub() = render("hub_charging", value = "45%", caption = "Weekend Car", state = "Charging")

    @Test
    fun rendersTheLongReading() = render("hub_long", value = "214 mi", caption = "A very long car name")

    @Test
    fun rendersRightToLeft() {
        // Arabic words stay right-to-left; the numeric reading keeps left-to-right order.
        render("hub_rtl", value = "72%", caption = "سيارتي", rtl = true)
    }

    @Test
    fun aLargeHubSaysTheRangeAndASmallOneDoesNot() {
        var size by mutableStateOf(76.dp)
        rule.setContent {
            MaterialTheme { WearFaceHub(value = "72%", caption = "", tint = Color.White, size = size, range = "181 mi") }
        }
        rule.onNodeWithText("181 mi").assertExists()
        size = 64.dp
        rule.onNodeWithText("181 mi").assertDoesNotExist()
    }
}

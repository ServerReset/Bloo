package com.bloo.bluelink.wear

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the whole watch car face - the ring, the quarters, the hub - at the round 384 px screen and
 * compares each state with a committed golden. Every input is plain data, so this is the real
 * surface, not a mock of it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w384dp-h384dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WearCarFaceRenderTest {
    @get:Rule
    val rule = createComposeRule()

    private fun actions(active: String? = null, chargeDetail: String = "80%") = listOf(
        WearQuickAction(label = "Lock", active = active == "Lock", detail = "Locked", onClick = {}),
        WearQuickAction(label = "Climate", active = active == "Climate", onClick = {}),
        WearQuickAction(label = "Charge", active = active == "Charge", detail = chargeDetail, onClick = {}),
        WearQuickAction(label = "Flash", onClick = {}),
    )

    private fun render(
        name: String,
        value: String = "72%",
        caption: String = "My Car",
        progress: Float? = 0.72f,
        limitPct: Int? = 80,
        stale: Boolean = false,
        carState: String = "",
        active: String? = null,
        actions: List<WearQuickAction?> = actions(),
    ) {
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    WearCarFace(
                        value = value,
                        caption = caption,
                        progress = progress,
                        limitPct = limitPct,
                        tint = Color(0xFF8AB4F8),
                        actions = actions,
                        modifier = Modifier.fillMaxSize(),
                        stale = stale,
                        carState = carState,
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(300)
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        GoldenImages.check(name, bitmap, File("src/test/resources/wear-golden"))
    }

    @Test
    fun rendersTheIdleFace() = render("face_idle")

    @Test
    fun rendersTheChargingFace() = render(
        "face_charging", value = "45%", caption = "Weekend Car", progress = 0.45f, carState = "Charging",
        actions = actions(active = "Charge", chargeDetail = "1h 55m"),
    )

    @Test
    fun rendersAStaleReading() = render("face_stale", stale = true)

    @Test
    fun rendersWithoutActions() = render("face_no_actions", actions = listOf(null, null, null, null))

    @Test
    fun rendersACarThatReportsNoLevel() = render("face_no_level", value = "Parked", progress = null, limitPct = null)
}

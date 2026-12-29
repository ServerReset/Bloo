package com.bloo.bluelink.widget

import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onFirst
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.ui.BlooTheme
import com.bloo.bluelink.ui.strings.LocalBlooStrings
import com.bloo.bluelink.ui.strings.StringsEn
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the configuration screen's live preview with a chosen set of readouts, at the 250x250 size, for judging by eye.
 * Runs only when RENDER is set (see AppRenderTest); the PNG lands in RENDER_OUT (default /tmp/widget_config_render).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetConfigRenderTest {
    @get:Rule val rule = createComposeRule()

    @Test fun `the readout choice draws at 250 by 250`() {
        if (System.getenv("RENDER") == null) return
        val car = VehicleSnapshot(
            vin = "A", name = "Ioniq", model = "IONIQ 5", isEv = true, percent = 72, rangeMi = 214,
            locked = true, charging = true, climateOn = true, chargeLimitPct = 80,
        )
        val choice = WidgetOptions(vin = "A", modules = listOf(WidgetModule.CHARGE, WidgetModule.RANGE, WidgetModule.CLIMATE, WidgetModule.CHARGE_LIMIT))
        val model = widgetModel(WidgetCars(sealed = false, cars = listOf(car), selectedVin = null), choice, strings = StringsEn)
        rule.setContent {
            BlooTheme {
                CompositionLocalProvider(LocalBlooStrings provides StringsEn) {
                    Box(Modifier.size(282.dp).background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                        WidgetPreview(model, null, choice, PreviewSize.LARGE)
                    }
                }
            }
        }
        val bitmap: Bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File(System.getenv("RENDER_OUT") ?: "/tmp/widget_config_render").apply { mkdirs() }
        File(dir, "config_250x250.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The whole setup screen at window sizes named in RENDER_CONFIG ("411x891 360x374"), each tab in turn. */
    @Test fun `the setup screen draws`() {
        val sizes = System.getenv("RENDER_CONFIG")?.split(' ')?.filter { it.isNotBlank() } ?: return
        val dir = File(System.getenv("RENDER_OUT") ?: "/tmp/widget_config_render").apply { mkdirs() }
        val cars = listOf(
            VehicleSnapshot(vin = "A", name = "My Car", model = "IONIQ 5", isEv = true, percent = 72, rangeMi = 214, locked = true, charging = false),
            VehicleSnapshot(vin = "B", name = "Weekend Car", model = "KONA", isEv = true, percent = 45, rangeMi = 120, locked = false, charging = true),
        )
        val loaded = Loaded(WidgetCars(sealed = false, cars = cars, selectedVin = "A"), strip = false, photos = emptyMap(), options = WidgetOptions(vin = "A"))
        val size = sizes.first().split('x').map { it.toInt() }
        org.robolectric.RuntimeEnvironment.setQualifiers("w${size[0]}dp-h${size[1]}dp-night-mdpi")
        rule.setContent {
            BlooTheme {
                CompositionLocalProvider(LocalBlooStrings provides StringsEn) {
                    androidx.compose.material3.Surface { ConfigScreen(loaded, 1) {} }
                }
            }
        }
        listOf(StringsEn.widgetCarGroup, StringsEn.widgetBackgroundGroup, StringsEn.widgetControlsGroup, StringsEn.widgetModulesGroup).forEachIndexed { i, label ->
            // A tile is its word, or at very large text and on a cover screen its symbol named for a screen reader.
            val named = androidx.compose.ui.test.hasText(label) or androidx.compose.ui.test.hasContentDescription(label)
            rule.onAllNodes(named and androidx.compose.ui.test.hasClickAction()).onFirst().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            rule.waitForIdle()
            val bitmap: Bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
            File(dir, "setup_${sizes.first()}_$i.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}

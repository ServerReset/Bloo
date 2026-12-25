package com.bloo.bluelink.widget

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
}

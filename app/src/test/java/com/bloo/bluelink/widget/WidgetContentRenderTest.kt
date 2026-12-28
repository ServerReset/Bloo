package com.bloo.bluelink.widget

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.BlooSize
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.testing.GoldenImages
import com.bloo.bluelink.ui.ColorPalette
import com.bloo.bluelink.ui.blooColorScheme
import com.bloo.bluelink.ui.strings.LocalBlooStrings
import com.bloo.bluelink.ui.strings.StringsEn
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the widget's Compose preview (the one the config screen shows, laid out from the SAME
 * plan as the live widget) for every preview size and state to /tmp/widget_content_*.png under
 * Robolectric, in the app's real night palette, so its look can be judged and changed without a
 * phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetContentRenderTest {
    private val car = VehicleSnapshot(
        vin = "SAMPLEVIN00000001", name = "My Car", model = "IONIQ 5", isEv = true,
        percent = 72, rangeMi = 214, locked = true, charging = false, climateOn = false, engineOn = false,
    )
    private val charging = car.copy(vin = "SAMPLEVIN00000002", name = "Weekend Car", percent = 45, charging = true, locked = false)

    @Test
    fun rendersEveryPreviewSize() {
        PreviewSize.entries.forEach { size -> render("${size.name.lowercase()}", car, size) }
    }

    @Test
    fun rendersTheChargingState() {
        render("charging", charging, PreviewSize.LARGE)
    }

    @Test
    fun rendersTheConfigurableLayouts() {
        // The two options a user can pick in the widget config screen, at the common size.
        render("compact", car, PreviewSize.LARGE, choice = WidgetOptions(compact = true))
        render("textlarge", car, PreviewSize.LARGE, choice = WidgetOptions(textSize = com.bloo.bluelink.widget.WidgetTextSize.LARGE))
    }

    @Test
    fun rendersAGasCar() {
        // No battery: no charge ring, the lock state is the value, the fuel level is a chip.
        val gas = car.copy(vin = "SAMPLEVIN00000003", name = "Dads Car", isEv = false, hasBattery = false, percent = null, charging = null, locked = false)
        render("gas", gas, PreviewSize.LARGE)
    }

    @Test
    fun rendersTheEmptyState() {
        render("empty", null, PreviewSize.LARGE)
    }

    @Test
    fun rendersEveryPalette() {
        com.bloo.bluelink.ui.ColorPalette.entries.forEach { palette ->
            render("palette_${palette.name.lowercase()}", car, PreviewSize.LARGE, palette = palette)
        }
    }

    @Test
    fun rendersAtALargeFontScale() {
        // Accessibility text size (1.3): the plan must still leave every line its room.
        PreviewSize.entries.forEach { size -> render("font130_${size.name.lowercase()}", car, size, fontScale = 1.3f) }
    }

    @Test
    fun rendersTheStripSettingsPreview() {
        render("strip_settings", car, PreviewSize.LARGE, strip = true)
        render("strip_settings_running", charging.copy(climateOn = true), PreviewSize.LARGE, strip = true, choice = WidgetOptions(textSize = WidgetTextSize.LARGE))
    }

    @Test
    fun rendersRightToLeft() {
        // Arabic strings in a right-to-left layout: the widget must mirror, not overflow or misalign.
        render("rtl", car, PreviewSize.LARGE, strings = com.bloo.bluelink.ui.strings.StringsAr, rtl = true)
    }

    @Test
    fun rendersTheLightTheme() {
        // The full qualifier string: setQualifiers replaces what it is given, and a bare
        // "notnight" also dropped the screen size and density.
        org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h891dp-notnight-xxhdpi")
        try {
            PreviewSize.entries.forEach { size -> render("light_${size.name.lowercase()}", car, size, dark = false) }
        } finally {
            org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h891dp-night-xxhdpi")
        }
    }

    private fun render(
        name: String,
        car: VehicleSnapshot?,
        size: PreviewSize,
        dark: Boolean = true,
        palette: com.bloo.bluelink.ui.ColorPalette = ColorPalette.BLUE,
        fontScale: Float? = null,
        strings: com.bloo.bluelink.ui.strings.BlooStrings = StringsEn,
        rtl: Boolean = false,
        choice: WidgetOptions = WidgetOptions(),
        strip: Boolean = false,
    ) {
        // The preview draws the widget on a stand-in wallpaper with a margin round it: room for that, or the widget would be
        // squeezed narrower than the size it is planned for.
        val margin = BlooSize.MicroGap18 * 2
        val width = (if (strip) 330.dp else size.width) + margin
        val height = (if (strip) BlooSize.StripPreview else size.height) + margin
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply {
            setContent {
                // The app's real palette, not a generic scheme: contrast can only be judged in its colours.
                MaterialTheme(
                    colorScheme = blooColorScheme(
                        context = activity,
                        dark = dark,
                        dynamicColor = false,
                        colorPalette = palette,
                        customPalette = null,
                        vibrancy = 1f,
                    ),
                ) {
                    CompositionLocalProvider(
                        LocalBlooStrings provides strings,
                        androidx.compose.ui.platform.LocalLayoutDirection provides
                            if (rtl) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr,
                        // The accessibility font scale, as the system would apply it to sp text.
                        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                            androidx.compose.ui.platform.LocalDensity.current.density,
                            fontScale ?: androidx.compose.ui.platform.LocalDensity.current.fontScale,
                        ),
                    ) {
                        val model = widgetModel(WidgetCars(sealed = false, cars = listOfNotNull(car)), choice, strings = strings)
                        Box(Modifier.size(width, height)) {
                            if (strip) StripPreview(model, null, choice, width.value) else WidgetPreview(model, null, choice, size)
                        }
                    }
                }
            }
        }
        activity.setContentView(view)
        shadowOf(Looper.getMainLooper()).idle()
        draw(view, width, height, "/tmp/widget_content_$name.png")
    }

    private fun draw(view: ComposeView, widthDp: Dp, heightDp: Dp, out: String) {
        val density = view.resources.displayMetrics.density
        val width = (widthDp.value * density).toInt()
        val height = (heightDp.value * density).toInt()
        view.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(out).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // Every surface has a reference: a silent visual regression fails here.
        GoldenImages.check(File(out).nameWithoutExtension, bitmap, File("src/test/resources/widget-golden"))
    }
}

package com.bloo.bluelink.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import com.bloo.bluelink.data.VehicleSnapshot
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
 * plan as the live widget) for every preview size to /tmp/widget_content_<size>.png under
 * Robolectric, so its look can be judged and changed without a phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetContentRenderTest {
    private val car = VehicleSnapshot(
        vin = "SAMPLEVIN00000001", name = "My Car", model = "IONIQ 5", isEv = true,
        percent = 72, rangeMi = 214, locked = true, charging = false, climateOn = false, engineOn = false,
    )

    @Test
    fun rendersEveryPreviewSize() {
        PreviewSize.entries.forEach { size ->
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            val view = ComposeView(activity).apply {
                setContent {
                    // The app real palette, not a generic scheme: contrast can only be judged in its colours.
                    MaterialTheme(
                        colorScheme = com.bloo.bluelink.ui.blooColorScheme(
                            context = activity,
                            dark = true,
                            dynamicColor = false,
                            colorPalette = com.bloo.bluelink.ui.ColorPalette.BLUE,
                            customPalette = null,
                            vibrancy = 1f,
                        ),
                    ) {
                        CompositionLocalProvider(LocalBlooStrings provides StringsEn) {
                            Box(Modifier.size(size.width, size.height)) {
                                WidgetPreview(car, null, Choice(), size)
                            }
                        }
                    }
                }
            }
            activity.setContentView(view)
            shadowOf(Looper.getMainLooper()).idle()
            draw(view, size)
        }
    }

    private fun draw(view: ComposeView, size: PreviewSize) {
        val density = view.resources.displayMetrics.density
        val width = (size.width.value * density).toInt()
        val height = (size.height.value * density).toInt()
        view.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File("/tmp/widget_content_${size.name.lowercase()}.png").outputStream()
            .use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

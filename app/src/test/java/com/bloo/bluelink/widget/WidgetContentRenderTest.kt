package com.bloo.bluelink.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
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
 * plan as the live widget) to /tmp/widget_content.png under Robolectric, so its look can be
 * judged and changed without a phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetContentRenderTest {
    @Test
    fun rendersTheLargeWidget() {
        val car = VehicleSnapshot(
            vin = "SAMPLEVIN00000001", name = "My Car", model = "IONIQ 5", isEv = true,
            percent = 72, rangeMi = 214, locked = true, charging = false, climateOn = false, engineOn = false,
        )
        val size = PreviewSize.LARGE
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply {
            setContent {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    CompositionLocalProvider(LocalBlooStrings provides StringsEn) {
                        Box(Modifier.size(size.width, size.height)) { WidgetPreview(car, null, Choice(), size) }
                    }
                }
            }
        }
        activity.setContentView(view)
        shadowOf(Looper.getMainLooper()).idle()
        draw(view, 1100, 1100)
    }

    private fun draw(view: androidx.compose.ui.platform.ComposeView, width: Int, height: Int) {
        view.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File("/tmp/widget_content.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

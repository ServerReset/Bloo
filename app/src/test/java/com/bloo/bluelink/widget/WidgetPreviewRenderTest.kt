package com.bloo.bluelink.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.LayoutInflater
import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.R
import com.bloo.bluelink.testing.GoldenImages
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the widget picker's static preview to /tmp/widget_preview.png so the design can be
 * judged and changed without a phone. 1100x700 px is a 4x3 widget at xxhdpi.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetPreviewRenderTest {
    @Test
    fun rendersThePickerPreview() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val view = LayoutInflater.from(context).inflate(R.layout.bloo_widget_preview, FrameLayout(context), false)
        draw(view, WIDTH, HEIGHT)
    }

    @Test
    fun rendersTheStripPreview() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val view = LayoutInflater.from(context).inflate(R.layout.bloo_strip_widget_preview, FrameLayout(context), false)
        draw(view, STRIP_WIDTH, STRIP_HEIGHT, "/tmp/widget_strip_preview.png")
    }

    @Test
    fun rendersTheStripPreviewRightToLeft() {
        // Arabic + explicit RTL layout direction (qualifier order matters: locale first, then ldrtl).
        org.robolectric.RuntimeEnvironment.setQualifiers("ar-rEG-ldrtl-w411dp-h891dp-night-xxhdpi")
        try {
            val context: Context = ApplicationProvider.getApplicationContext()
            val view = LayoutInflater.from(context).inflate(R.layout.bloo_strip_widget_preview, FrameLayout(context), false)
            // An unattached inflated view keeps LTR; the launcher attaches it, so say the direction here.
            view.layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
            draw(view, STRIP_WIDTH, STRIP_HEIGHT, "/tmp/widget_strip_preview_rtl.png")
        } finally {
            org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h891dp-night-xxhdpi")
        }
    }

    private fun draw(view: View, width: Int, height: Int, out: String = "/tmp/widget_preview.png") {
        view.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(out).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // Every surface has a reference: a silent visual regression fails here.
        GoldenImages.check(File(out).nameWithoutExtension, bitmap, File("src/test/resources/widget-golden"))
    }

    private companion object {
        const val WIDTH = 1100
        const val HEIGHT = 700
        const val STRIP_WIDTH = 1100
        const val STRIP_HEIGHT = 300
    }
}

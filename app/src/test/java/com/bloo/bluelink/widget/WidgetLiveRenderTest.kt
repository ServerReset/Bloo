package com.bloo.bluelink.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.testing.GoldenImages
import com.bloo.bluelink.ui.strings.BlooStrings
import com.bloo.bluelink.ui.strings.StringsAr
import com.bloo.bluelink.ui.strings.StringsEn
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The widgets as a launcher shows them: the real Glance content, turned into RemoteViews, inflated and drawn, at the sizes and in the
 * states a person can meet. (WidgetContentRenderTest draws the settings screen's preview, not this.)
 */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetLiveRenderTest {
    private val car = VehicleSnapshot(
        vin = "SAMPLEVIN00000001", name = "My Car", model = "IONIQ 5", isEv = true,
        percent = 72, rangeMi = 214, locked = true, charging = false, climateOn = false, engineOn = false,
    )
    private val charging = car.copy(name = "Weekend Car", percent = 45, charging = true, chargeMinutes = 95, locked = false, climateOn = true)
    private val gas = car.copy(name = "Dads Car", isEv = false, hasBattery = false, percent = null, charging = null, locked = false)
    private val detailed = car.copy(chargeLimitPct = 80, odometer = "12,480 mi", lastServiceMiles = 300)
    private val soon get() = System.currentTimeMillis()

    @Test
    fun theCardAtEverySize() = listOf(
        110 to 110, 110 to 260, 180 to 110, 180 to 250, 250 to 110, 250 to 180, 250 to 250, 330 to 180, 340 to 150, 390 to 390, 480 to 480,
    ).forEach { (w, h) -> card("${w}x$h", detailed, w, h) }

    @Test
    fun theCardInEveryState() {
        card("charging", charging)
        card("gas", gas)
        card("pending", car, prefs = mutablePreferencesOf(WidgetKeys.PENDING to "${car.vin}:${CarAction.TOGGLE_LOCK}"))
        card("armed", car, prefs = mutablePreferencesOf(WidgetKeys.ARMED to "${car.vin}|$soon"))
        card("note", car, prefs = mutablePreferencesOf(WidgetKeys.NOTE to "Couldn't reach the car|$soon"))
        card("no_car", null)
        card("sealed", null, sealed = true)
        card("options", charging, prefs = mutablePreferencesOf(
            WidgetKeys.LEVEL_TINT to true, WidgetKeys.COMPACT to true, WidgetKeys.SHOW_CLIMATE to false, WidgetKeys.SHOW_REFRESH to false,
            WidgetKeys.CORNER to WidgetCorner.LARGE.ordinal, WidgetKeys.TEXT_SIZE to WidgetTextSize.LARGE.ordinal,
        ))
        card("tall_tint", charging, 250, 420, prefs = mutablePreferencesOf(WidgetKeys.LEVEL_TINT to true))
        card("arabic", charging, strings = StringsAr)
    }

    @Test
    fun theStripAtEverySize() = listOf(200 to 56, 250 to 56, 330 to 72, 410 to 72, 330 to 140).forEach { (w, h) -> strip("${w}x$h", car, w, h) }

    @Test
    fun theStripInEveryState() {
        strip("charging", charging, prefs = mutablePreferencesOf(WidgetKeys.LEVEL_TINT to true))
        strip("gas", gas)
        strip("pending", car, prefs = mutablePreferencesOf(WidgetKeys.PENDING to "${car.vin}:${CarAction.TOGGLE_CLIMATE}"))
        strip("armed", car, prefs = mutablePreferencesOf(WidgetKeys.ARMED to "${car.vin}|$soon"))
        strip("note", car, prefs = mutablePreferencesOf(WidgetKeys.NOTE to "Couldn't reach the car|$soon"))
        strip("no_car", null)
        strip("options", car, prefs = mutablePreferencesOf(
            WidgetKeys.STRIP_SHAPE to StripShape.SQUARE.ordinal, WidgetKeys.STRIP_CONTROLS to "flash,climate",
            WidgetKeys.TEXT_SIZE to WidgetTextSize.SMALL.ordinal,
        ))
    }

    @Test
    fun byDay() {
        RuntimeEnvironment.setQualifiers("w411dp-h891dp-notnight-xhdpi")
        try {
            card("day", detailed)
            strip("day", car)
        } finally {
            RuntimeEnvironment.setQualifiers("w411dp-h891dp-night-xhdpi")
        }
    }

    private fun card(
        name: String, car: VehicleSnapshot?, width: Int = 250, height: Int = 250, prefs: Preferences = emptyPreferences(),
        sealed: Boolean = false, strings: BlooStrings = StringsEn,
    ) = draw("widget_live_card_$name", BlooWidget(), car, width, height, prefs, sealed, strings)

    private fun strip(name: String, car: VehicleSnapshot?, width: Int = 330, height: Int = 72, prefs: Preferences = emptyPreferences()) =
        draw("widget_live_strip_$name", BlooStripWidget(), car, width, height, prefs, sealed = false, StringsEn)

    private fun draw(
        name: String, widget: BlooGlanceWidget, car: VehicleSnapshot?, width: Int, height: Int, prefs: Preferences, sealed: Boolean, strings: BlooStrings,
    ) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // No photo: loading one is real I/O inside the composition, which compose() never finishes waiting for.
        val state = prefs.toMutablePreferences().apply { set(WidgetKeys.SHOW_PHOTO, false) }
        val views = runBlocking {
            kotlinx.coroutines.withTimeout(20_000) { GlanceRemoteViews().compose(context, DpSize(width.dp, height.dp), state) {
                CompositionLocalProvider(LocalWidgetStrings provides strings, LocalWidgetMetric provides false) {
                    GlanceTheme { widget.Content(WidgetCars(sealed = sealed, cars = listOfNotNull(car))) }
                }
            }.remoteViews }
        }
        val density = context.resources.displayMetrics.density
        val w = (width * density).toInt()
        val h = (height * density).toInt()
        val host = FrameLayout(context)
        host.addView(views.apply(context, host), FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        host.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY))
        host.layout(0, 0, w, h)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        // A wallpaper stand-in, so the corners show.
        val canvas = Canvas(bitmap).apply { drawColor(Color.rgb(70, 90, 110)) }
        host.draw(canvas)
        GoldenImages.check(name, bitmap, File("src/test/resources/widget-golden"))
    }
}

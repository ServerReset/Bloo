package com.bloo.bluelink.widget

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.emptyPreferences
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.ui.strings.StringsEn
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Every widget size the launcher can hand the app (the widget is resizable from 2x2 to 5x5):
 * each one composes without error and still shows the car it is about.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class WidgetSizesTest {
    private val car = VehicleSnapshot(
        vin = "SAMPLEVIN00000001", name = "My Car", model = "IONIQ 5", isEv = true,
        percent = 72, rangeMi = 214, locked = true, charging = false, climateOn = false, engineOn = false,
    )

    @Test
    fun everySizeComposesAndNamesTheCar() {
        sizes.forEach { size ->
            runGlanceAppWidgetUnitTest {
                setAppWidgetSize(size)
                setContext(ApplicationProvider.getApplicationContext())
                setState(emptyPreferences())
                provideComposable {
                    CompositionLocalProvider(
                        LocalWidgetStrings provides StringsEn,
                        LocalWidgetMetric provides false,
                    ) {
                        GlanceTheme {
                            BlooWidget().Content(WidgetCars(sealed = false, cars = listOf(car)))
                        }
                    }
                }
                awaitIdle()
                onNode(hasText("My Car")).assertExists()
                // The value is what a glance is for: it must be there at every size.
                onNode(hasText("72%")).assertExists()
            }
        }
    }

    @Test
    fun everySizeComposesWhenSealed() {
        sizes.forEach { size ->
            runGlanceAppWidgetUnitTest {
                setAppWidgetSize(size)
                setContext(ApplicationProvider.getApplicationContext())
                setState(emptyPreferences())
                provideComposable {
                    CompositionLocalProvider(
                        LocalWidgetStrings provides StringsEn,
                        LocalWidgetMetric provides false,
                    ) {
                        GlanceTheme {
                            BlooWidget().Content(WidgetCars(sealed = true, cars = emptyList()))
                        }
                    }
                }
                awaitIdle()
            }
        }
    }

    private companion object {
        // ~70dp per cell, the launcher's usual cell, from the smallest 2x2 to the largest 5x5.
        val sizes = listOf(
            DpSize(110.dp, 110.dp), DpSize(180.dp, 110.dp), DpSize(180.dp, 180.dp),
            DpSize(250.dp, 110.dp), DpSize(250.dp, 180.dp), DpSize(250.dp, 250.dp),
            DpSize(320.dp, 180.dp), DpSize(320.dp, 250.dp), DpSize(320.dp, 320.dp),
            DpSize(390.dp, 390.dp),
        )
    }

    @Test
    fun everyStripSizeComposes() {
        val stripSizes = listOf(
            DpSize(250.dp, 56.dp), DpSize(300.dp, 56.dp), DpSize(400.dp, 56.dp),
            DpSize(250.dp, 80.dp), DpSize(320.dp, 100.dp),
        )
        stripSizes.forEach { size ->
            runGlanceAppWidgetUnitTest {
                setAppWidgetSize(size)
                setContext(ApplicationProvider.getApplicationContext())
                setState(emptyPreferences())
                provideComposable {
                    CompositionLocalProvider(
                        LocalWidgetStrings provides StringsEn,
                        LocalWidgetMetric provides false,
                    ) {
                        GlanceTheme {
                            BlooStripWidget().Content(WidgetCars(sealed = false, cars = listOf(car)))
                        }
                    }
                }
                awaitIdle()
                onNode(hasText("My Car")).assertExists()
            }
        }
    }

    @Test
    fun theWidgetShowsTheAppsSelectedCarWhenItHasNoCarOfItsOwn() {
        val other = car.copy(vin = "SAMPLEVIN00000002", name = "Other Car")
        runGlanceAppWidgetUnitTest {
            setAppWidgetSize(DpSize(250.dp, 250.dp))
            setContext(ApplicationProvider.getApplicationContext())
            setState(emptyPreferences())
            provideComposable {
                CompositionLocalProvider(
                    LocalWidgetStrings provides StringsEn,
                    LocalWidgetMetric provides false,
                ) {
                    GlanceTheme {
                        BlooWidget().Content(WidgetCars(sealed = false, cars = listOf(car, other), selectedVin = other.vin))
                    }
                }
            }
            awaitIdle()
            onNode(hasText("Other Car")).assertExists()
        }
    }
}

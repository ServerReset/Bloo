package com.bloo.bluelink.widget

import com.bloo.bluelink.data.VehicleSnapshot
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class WidgetBodyLayoutTest {
    private val snapshot = VehicleSnapshot(vin = "SAMPLEVIN00000001", name = "My Car", model = "IONIQ 5", isEv = true, percent = 72, locked = true, chargeLimitPct = 80)

    private fun car(options: WidgetOptions = WidgetOptions()) =
        widgetModel(WidgetCars(sealed = false, cars = listOf(snapshot)), options) as WidgetModel.Car

    @Test fun theTextSizeAndSystemFontScaleAreBothBudgeted() {
        val opts = WidgetOptions(textSize = WidgetTextSize.LARGE)
        val layout = layoutCard(car(opts), opts, 250f, 250f, systemFontScale = 1.3f)
        assertEquals(planWidget(250f, 250f, 1.3f * opts.textSize.scale, false, 3, car(opts).controls.size), layout.plan)
        assertEquals(layout.plan.valueSp * opts.textSize.scale, layout.valueSp)
    }

    @Test fun theButtonsAreThePlansRows() {
        val layout = layoutCard(car(), WidgetOptions(), 150f, 300f, 1f)
        assertEquals(layout.plan.maxActions, layout.controls.sumOf { it.size })
        assertTrue(layout.controls.all { it.size <= layout.plan.gridColumns }, "$layout")
    }

    @Test fun extrasOffKeepsTheBarAndChipsAway() {
        val opts = WidgetOptions(extras = false)
        val layout = layoutCard(car(opts), opts, 250f, 480f, 1f)
        assertNull(layout.barPercent)
        assertTrue(layout.chips.isEmpty())
    }

    @Test fun aNoteTakesTheStatusAndTheStripsName() {
        val noted = car().copy(note = "Couldn't reach the car")
        assertEquals(noted.note, layoutCard(noted, WidgetOptions(), 250f, 250f, 1f).status)
        assertEquals(noted.note, layoutStrip(noted, WidgetOptions(), 330f, 72f, 1f).title)
    }

    @Test fun theStripShowsAStateLineOnlyWhenTall() {
        assertNull(layoutStrip(car(), WidgetOptions(), 330f, 72f, 1f).state)
        assertEquals(car().stateLine, layoutStrip(car(), WidgetOptions(), 330f, 140f, 1f).state)
    }
}

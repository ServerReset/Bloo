package com.bloo.bluelink.widget

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.rangeLabel
import com.bloo.bluelink.ui.strings.StringsEn
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class WidgetModulesTest {
    private val car = VehicleSnapshot(
        vin = "A", name = "Ioniq", model = "IONIQ 5", isEv = true, percent = 72, rangeMi = 214,
        locked = true, charging = true, climateOn = true, chargeLimitPct = 80,
    )

    private fun model(options: WidgetOptions): WidgetModel.Car =
        assertIs<WidgetModel.Car>(widgetModel(WidgetCars(sealed = false, cars = listOf(car), selectedVin = null), options))

    @Test fun `stored keys read back, unknown and repeated ones are dropped`() {
        assertEquals(listOf(WidgetModule.RANGE, WidgetModule.LOCK), WidgetModule.parse("range,bogus,range,lock"))
        assertEquals(emptyList(), WidgetModule.parse(""))
        assertNull(WidgetModule.parse(null))
        val all = WidgetModule.DEFAULT.reversed()
        assertEquals(all, WidgetModule.parse(WidgetModule.encode(all)))
    }

    @Test fun `an unconfigured widget shows every module in the default order`() {
        assertEquals(WidgetModule.DEFAULT, WidgetOptions.of(mutablePreferencesOf()).modules)
        assertEquals(WidgetModule.DEFAULT, WidgetOptions().modules)
    }

    @Test fun `a widget configured before modules keeps its refresh choice and its other readouts`() {
        val off = WidgetOptions.of(mutablePreferencesOf(WidgetKeys.SHOW_REFRESH to false)).modules
        assertEquals(WidgetModule.DEFAULT.filter { it != WidgetModule.REFRESH }, off)
        assertTrue(WidgetModule.REFRESH in WidgetOptions.of(mutablePreferencesOf(WidgetKeys.SHOW_REFRESH to true)).modules)
    }

    @Test fun `a stored list wins over the older refresh switch`() {
        val prefs = mutablePreferencesOf(WidgetKeys.SHOW_REFRESH to false, WidgetKeys.MODULES to "refresh,charge")
        assertEquals(listOf(WidgetModule.REFRESH, WidgetModule.CHARGE), WidgetOptions.of(prefs).modules)
    }

    @Test fun `modules are stored with the widget and read back, an empty choice too`() {
        val prefs = mutablePreferencesOf()
        WidgetOptions(modules = listOf(WidgetModule.RANGE, WidgetModule.LOCK)).writeTo(prefs)
        assertEquals(listOf(WidgetModule.RANGE, WidgetModule.LOCK), WidgetOptions.of(prefs).modules)
        WidgetOptions(modules = emptyList()).writeTo(prefs)
        assertEquals(emptyList(), WidgetOptions.of(prefs).modules)
    }

    @Test fun `toggling shows a hidden module at the end and hides a shown one`() {
        assertEquals(listOf(WidgetModule.LOCK, WidgetModule.RANGE, WidgetModule.CHARGE), listOf(WidgetModule.LOCK, WidgetModule.RANGE).toggled(WidgetModule.CHARGE))
        assertEquals(listOf(WidgetModule.RANGE), listOf(WidgetModule.LOCK, WidgetModule.RANGE).toggled(WidgetModule.LOCK))
    }

    @Test fun `moving later swaps with the next, and the last goes back to the front`() {
        val order = listOf(WidgetModule.LOCK, WidgetModule.CHARGE, WidgetModule.RANGE)
        assertEquals(listOf(WidgetModule.CHARGE, WidgetModule.LOCK, WidgetModule.RANGE), order.movedLater(WidgetModule.LOCK))
        assertEquals(listOf(WidgetModule.RANGE, WidgetModule.LOCK, WidgetModule.CHARGE), order.movedLater(WidgetModule.RANGE))
        assertEquals(listOf(WidgetModule.LOCK), listOf(WidgetModule.LOCK).movedLater(WidgetModule.LOCK))
        assertEquals(order, order.movedLater(WidgetModule.CLIMATE))
    }

    @Test fun `a hidden charge figure leaves the lock word as the big value`() {
        val m = model(WidgetOptions(vin = "A", modules = listOf(WidgetModule.LOCK, WidgetModule.RANGE)))
        assertEquals(StringsEn.locked, m.value)
        assertFalse(m.stateLine.orEmpty().contains(StringsEn.locked))
    }

    @Test fun `a shown charge figure is the big value, and the lock moves to the status line`() {
        val m = model(WidgetOptions(vin = "A", modules = listOf(WidgetModule.CHARGE, WidgetModule.LOCK)))
        assertEquals("72%", m.value)
        assertTrue(m.stateLine.orEmpty().contains(StringsEn.locked))
    }

    @Test fun `the status line follows the order of its modules`() {
        val range = assertNotNull(car.rangeLabel(false))
        val lockFirst = model(WidgetOptions(vin = "A", modules = listOf(WidgetModule.LOCK, WidgetModule.RANGE, WidgetModule.CHARGE))).stateLine.orEmpty()
        val rangeFirst = model(WidgetOptions(vin = "A", modules = listOf(WidgetModule.RANGE, WidgetModule.CHARGE, WidgetModule.LOCK))).stateLine.orEmpty()
        assertTrue(lockFirst.indexOf(StringsEn.locked) < lockFirst.indexOf(range), lockFirst)
        assertTrue(rangeFirst.indexOf(range) < rangeFirst.indexOf(StringsEn.locked), rangeFirst)
    }

    @Test fun `a module that is off takes its words out of the status line`() {
        assertEquals(StringsEn.parkedWord, model(WidgetOptions(vin = "A", modules = listOf(WidgetModule.CLIMATE))).stateLine)
        val noRange = model(WidgetOptions(vin = "A", modules = listOf(WidgetModule.CHARGE))).stateLine.orEmpty()
        assertFalse(noRange.contains(assertNotNull(car.rangeLabel(false))))
    }

    @Test fun `chips and the detail line follow the climate and charge limit modules`() {
        val climateOnly = model(WidgetOptions(vin = "A", modules = listOf(WidgetModule.CLIMATE)))
        assertEquals(1, climateOnly.chips.size)
        assertTrue(climateOnly.chips.single().on)
        val both = model(WidgetOptions(vin = "A", modules = listOf(WidgetModule.CHARGE_LIMIT, WidgetModule.CLIMATE)))
        assertEquals(2, both.chips.size)
        assertEquals(0, model(WidgetOptions(vin = "A", modules = emptyList())).chips.size)
        assertNotNull(car.detailLine(chargeLimit = true))
        assertNull(car.detailLine(chargeLimit = false))
    }

    @Test fun `the refresh module is the header button`() {
        val without = model(WidgetOptions(vin = "A", modules = listOf(WidgetModule.LOCK)))
        assertFalse(layoutCard(without, WidgetOptions(modules = listOf(WidgetModule.LOCK)), 250f, 250f, 1f).plan.refresh)
        val with = model(WidgetOptions(vin = "A", modules = listOf(WidgetModule.REFRESH)))
        assertTrue(layoutCard(with, WidgetOptions(modules = listOf(WidgetModule.REFRESH)), 250f, 250f, 1f).plan.refresh)
    }
}

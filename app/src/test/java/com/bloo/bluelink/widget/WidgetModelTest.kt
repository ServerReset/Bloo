package com.bloo.bluelink.widget

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.VehicleSnapshot
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class WidgetModelTest {
    private val ev = VehicleSnapshot(vin = "A", name = "Ioniq", model = "IONIQ 5", isEv = true, percent = 72, rangeMi = 214, locked = true, charging = false, climateOn = false)
    private val other = ev.copy(vin = "B", name = "Kona")

    private fun data(vararg cars: VehicleSnapshot, selected: String? = null, sealed: Boolean = false) =
        WidgetCars(sealed = sealed, cars = cars.toList(), selectedVin = selected)

    private fun car(data: WidgetCars, options: WidgetOptions = WidgetOptions()) = assertIs<WidgetModel.Car>(widgetModel(data, options))

    @Test fun `no cars and sealed show no car`() {
        assertEquals(WidgetModel.NoCar, widgetModel(data(), WidgetOptions()))
        // Sealed wins even if cars were somehow handed in.
        assertEquals(WidgetModel.Sealed, widgetModel(data(ev, sealed = true), WidgetOptions()))
    }

    @Test fun `a removed car falls back to the selected one, then the first`() {
        val own = WidgetOptions(vin = "B")
        assertEquals("B", car(data(ev, other), own).vin)
        assertEquals("A", car(data(ev), own).vin)
        assertEquals("B", car(data(ev, other, selected = "B"), WidgetOptions(vin = "GONE")).vin)
    }

    @Test fun `the same inputs give equal models, a changed car does not`() {
        assertEquals(car(data(ev)), car(data(ev.copy())))
        assertTrue(car(data(ev)) != car(data(ev.copy(locked = false))))
    }

    @Test fun `stale only after half an hour, never for a car never read`() {
        val now = 10_000_000_000L
        fun at(fetchedAt: Long) = assertIs<WidgetModel.Car>(
            widgetModel(data(ev.copy(fetchedAt = fetchedAt)), WidgetOptions(), now = now, updatedLabel = { if (it > 0) "at $it" else null }),
        )
        assertTrue(at(now - 31 * 60_000L).stale)
        assertTrue(!at(now - 29 * 60_000L).stale)
        assertTrue(!at(0L).stale)
        assertNull(at(0L).updated)
        assertEquals("at $now", at(now).updated)
    }

    @Test fun `charging lights the button, the chip and the state line`() {
        val m = car(data(ev.copy(charging = true, chargeMinutes = 95)), WidgetOptions(levelTint = true))
        assertTrue(m.controls.single { it.action == CarAction.TOGGLE_CHARGE }.active)
        assertTrue(m.chips.any { it.on })
        assertTrue("Charging" in m.stateLine, m.stateLine)
        assertTrue(m.levelArgb != null)
    }

    @Test fun `unknown values are left out, not made up`() {
        val m = car(
            data(ev.copy(percent = null, rangeMi = null, locked = null, charging = null, climateOn = null)),
            WidgetOptions(levelTint = true),
        )
        assertEquals("-", m.value)
        assertNull(m.percent)
        assertNull(m.levelArgb)
        assertNull(m.detailLine)
        assertEquals(emptyList(), m.chips)
        assertEquals("Parked", m.stateLine)
    }

    @Test fun `a gas car has no charge button, and its strip always has one`() {
        val gas = ev.copy(isEv = false, hasBattery = false, percent = null)
        val m = car(data(gas), WidgetOptions(stripControls = listOf(StripControl.CHARGE)))
        assertTrue(m.controls.none { it.action == CarAction.TOGGLE_CHARGE })
        assertEquals(listOf(CarAction.TOGGLE_LOCK), m.stripControls.map { it.action })
        assertEquals("Locked", m.value)
    }

    @Test fun `marks belong to their car and expire`() {
        val now = 10_000_000_000L
        val prefs = mutablePreferencesOf(
            WidgetKeys.PENDING to pending("A", CarAction.REFRESH, now),
            WidgetKeys.ARMED to "A|$now",
            WidgetKeys.NOTE to "Nope|$now",
        )
        fun model(vin: String, at: Long) = assertIs<WidgetModel.Car>(widgetModel(data(ev, other), WidgetOptions(vin = vin), prefs, now = at))
        val fresh = model("A", now)
        assertTrue(fresh.refreshBusy && fresh.controls.first().armed)
        assertEquals("Nope", fresh.note)
        val elsewhere = model("B", now)
        assertTrue(!elsewhere.refreshBusy && !elsewhere.controls.first().armed)
        val later = model("A", now + 3_600_000L)
        assertTrue(!later.controls.first().armed)
        assertNull(later.note)
    }

    @Test fun `options survive being written and read back`() {
        val chosen = WidgetOptions(
            vin = "B", climate = false, compact = true, levelTint = true, corner = WidgetCorner.LARGE,
            textSize = WidgetTextSize.LARGE, stripShape = StripShape.SQUARE, stripControls = listOf(StripControl.FLASH, StripControl.LOCK),
        )
        assertEquals(chosen, WidgetOptions.of(mutablePreferencesOf().also(chosen::writeTo)))
    }
}

/** A pending mark as this process leaves it, for a model built at [at]. */
internal fun pending(vin: String, action: String, at: Long = System.currentTimeMillis()): String =
    mutablePreferencesOf().also { it.claimPending(vin, action, at) }[WidgetKeys.PENDING]!!

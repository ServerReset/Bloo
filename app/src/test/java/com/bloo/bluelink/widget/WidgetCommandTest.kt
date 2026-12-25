package com.bloo.bluelink.widget

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.VehicleSnapshot
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

/** What a widget tap may do: which direction, whether it needs the app's authentication, and how long it counts as pending. */
class WidgetCommandTest {
    private val car = VehicleSnapshot(vin = "A", name = "Ioniq", model = "IONIQ 5", isEv = true, percent = 72, locked = true, climateOn = false, charging = false)
    private val now = 10_000_000_000L
    private val lock = CarAction.TOGGLE_LOCK

    private fun prefs(mark: PendingMark) = mutablePreferencesOf(WidgetKeys.PENDING to mark.encode())

    @Test fun `a mark is pending only for its car, while its process lives and it is young`() {
        val p = prefs(PendingMark("A", lock, at = now, process = "p"))
        assertEquals(lock, p.pendingFor("A", now + 1_000, process = "p"))
        assertNull(p.pendingFor("B", now, process = "p"))
        assertNull(p.pendingFor("A", now + 1_000, process = "q"), "the process that was sending it died")
        assertNull(p.pendingFor("A", now + PENDING_MS, process = "p"), "timed out")
        assertNull(mutablePreferencesOf(WidgetKeys.PENDING to "A:$lock").pendingFor("A", now, process = "p"), "an old build's marker never sticks")
    }

    @Test fun `a second tap cannot claim what is already pending`() {
        val prefs = mutablePreferencesOf()
        assertTrue(prefs.claimPending("A", lock, now, process = "p"))
        assertFalse(prefs.claimPending("A", lock, now + 100, process = "p"))
        assertTrue(prefs.claimPending("A", lock, now + PENDING_MS, process = "p"), "a timed out one can be retried")
    }

    @Test fun `the direction is fixed at the tap`() {
        assertEquals(CarAction.UNLOCK, widgetCommandFor(car, lock))
        assertEquals(CarAction.LOCK, widgetCommandFor(car.copy(locked = false), lock))
        assertEquals(CarAction.LOCK, widgetCommandFor(car.copy(locked = null), lock))
        assertEquals(CarAction.CLIMATE_ON, widgetCommandFor(car.copy(climateOn = null), CarAction.TOGGLE_CLIMATE))
        assertEquals(CarAction.CLIMATE_OFF, widgetCommandFor(car.copy(climateOn = true), CarAction.TOGGLE_CLIMATE))
        assertEquals(CarAction.FLASH_LIGHTS, widgetCommandFor(car, CarAction.FLASH_LIGHTS))
    }

    @Test fun `unlock and start ask for the app's authentication when the app lock is on`() {
        fun needs(car: VehicleSnapshot, appLock: Boolean) = assertIs<WidgetModel.Car>(
            widgetModel(WidgetCars(sealed = false, cars = listOf(car), appLock = appLock), WidgetOptions(flash = true)),
        ).controls.filter { it.needsAuth }.map { it.action }.toSet()
        assertEquals(setOf(lock, CarAction.TOGGLE_CLIMATE), needs(car, appLock = true))
        assertEquals(emptySet(), needs(car.copy(locked = false, climateOn = true), appLock = true), "locking and stopping are free")
        assertEquals(emptySet(), needs(car, appLock = false))
    }
}

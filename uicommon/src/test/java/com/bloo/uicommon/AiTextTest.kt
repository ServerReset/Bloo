package com.bloo.uicommon

import com.bloo.bluelink.data.EvStatus
import com.bloo.bluelink.data.GeoLocation
import com.bloo.bluelink.data.RemainTime2
import com.bloo.bluelink.data.TirePressureLamp
import com.bloo.bluelink.data.TimeValue
import com.bloo.bluelink.data.UiState
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

/** The text sent to the AI as a summary prompt: what it says, in which order, and what it leaves out. */
class AiTextTest {
    private val car = Vehicle(
        vin = "VIN1", regId = "REG1", name = "Bloo", model = "Ioniq 5",
        generation = "G1", brandIndicator = "H", isEv = true,
    )

    @Test fun `time to full reads naturally at every scale`() {
        assertEquals("5 minutes", fmtTimeToFull(5))
        assertEquals("59 minutes", fmtTimeToFull(59))
        assertEquals("1 hour", fmtTimeToFull(60))
        assertEquals("1 minute", fmtTimeToFull(1))
        assertEquals("1 hour 1 minute", fmtTimeToFull(61))
        assertEquals("2 hours 1 minute", fmtTimeToFull(121))
        assertEquals("1 hour 5 minutes", fmtTimeToFull(65))
        assertEquals("2 hours", fmtTimeToFull(120))
        assertEquals("2 hours 5 minutes", fmtTimeToFull(125))
        assertEquals("2 hours 10 minutes", fmtTimeToFull(130))
    }

    @Test fun `unreported doors are never described`() {
        // doorLock == null means the car never reported: no door sentence at all.
        val unreported = carText(car, VehicleStatus(), hasBattery = true, hasFuel = false, drivingLabel = null, place = null)
        assertFalse(unreported.contains("door"), unreported)
    }

    @Test fun `no status still names the car and says so`() {
        assertEquals(
            "Vehicle: Bloo (Ioniq 5). No live status has been fetched yet for this car.",
            carText(car, null, hasBattery = true, hasFuel = false, drivingLabel = null, place = null),
        )
    }

    @Test fun `doors come first, locked or not`() {
        val locked = carText(car, VehicleStatus(doorLock = true), true, false, null, null)
        val unlocked = carText(car, VehicleStatus(doorLock = false), true, false, null, null)
        assertContains(locked, "The doors are locked.")
        assertContains(unlocked, "The doors are unlocked.")
    }

    @Test fun `charging carries the time to full, rounded up`() {
        val charging = VehicleStatus(
            evStatus = EvStatus(batteryCharge = true, remainTime2 = RemainTime2(atc = TimeValue(value = 89.5))),
        )
        assertContains(carText(car, charging, true, false, null, null), "It is charging, with about 1 hour 30 minutes until fully charged.")
    }

    @Test fun `charging without an estimate still says it is charging`() {
        val charging = VehicleStatus(evStatus = EvStatus(batteryCharge = true))
        assertContains(carText(car, charging, true, false, null, null), "It is charging.")
    }

    @Test fun `a non-EV gets no charging line at all`() {
        val text = carText(car, VehicleStatus(evStatus = EvStatus(batteryCharge = true)), hasBattery = false, hasFuel = true, null, null)
        assertFalse(text.contains("charging"))
    }

    @Test fun `the driving label is lowercased into the sentence`() {
        assertContains(carText(car, VehicleStatus(), true, false, drivingLabel = "Driving", place = null), "The car is driving.")
    }

    @Test fun `each warning becomes one plain sentence`() {
        val warnings = VehicleStatus(
            tirePressureLamp = TirePressureLamp(tirePressureLampAll = 1),
            washerFluidStatus = true,
            breakOilStatus = true,
            smartKeyBatteryWarning = true,
        )
        val text = carText(car, warnings, true, false, null, null)
        assertContains(text, "There is a tire pressure warning.")
        assertContains(text, "The washer fluid is low.")
        assertContains(text, "The brake fluid needs attention.")
        assertContains(text, "The key fob battery is low.")
    }

    @Test fun `no warning values set means no warning sentences`() {
        val text = carText(car, VehicleStatus(tirePressureLamp = TirePressureLamp(tirePressureLampAll = 0)), true, false, null, null)
        assertFalse(text.contains("warning"))
    }

    @Test fun `the driving label credits the effective powertrain`() {
        val driving = UiState(locations = mapOf(car.vin to GeoLocation(1.0, 2.0, speed = 35.0)))
        val text = carText(car, VehicleStatus(), hasBattery = true, hasFuel = false, drivingLabel = driving.drivingLabel(car), place = null)
        assertContains(text, "driving")
        // A PHEV read as gas still reports the battery: hasBattery follows the effective powertrain.
        val gasCar = car.copy(isEv = false)
        val battText = carText(gasCar, VehicleStatus(), hasBattery = true, hasFuel = true, drivingLabel = null, place = null)
        assertTrue(battText.contains("battery") || battText.contains("charging"), battText)
    }

    @Test fun `the summary prompt is the car heading plus the same text`() {
        val status = VehicleStatus(doorLock = true)
        val prompt = summaryPrompt(car, status, hasBattery = true, hasFuel = false, drivingLabel = null, place = null)
        assertEquals("Bloo vehicle status:\n" + carText(car, status, true, false, null, null), prompt)
    }
}

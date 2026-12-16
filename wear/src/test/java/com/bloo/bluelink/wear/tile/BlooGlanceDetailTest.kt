package com.bloo.bluelink.wear

import com.bloo.bluelink.data.VehicleSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals

/** The line under the tile's value: the car's state and next number, never the value again. */
class BlooGlanceDetailTest {
    @Test fun `a no-battery car does not say Locked twice`() {
        // The value is the lock state when there is no charge to show, so the line drops it.
        assertEquals("Parked", glanceDetail("Locked", "Parked", "Locked"))
    }

    @Test fun `an EV keeps its state and next number`() {
        assertEquals("Parked · 181 mi", glanceDetail("72%", "Parked", "181 mi"))
        assertEquals("Charging · 45 min left", glanceDetail("72%", "Charging", "45 min left"))
    }

    @Test fun `the same word twice is said once`() {
        assertEquals("Parked", glanceDetail("72%", "Parked", "Parked"))
    }

    @Test fun `nothing to say is an empty line`() {
        assertEquals("", glanceDetail("Locked", null, null))
    }

    @Test fun `with no charge and no lock state the range is the value`() {
        // Seen on the watch emulator: locked unknown and no percentage showed a bare dash though the car knew its range.
        val car = VehicleSnapshot(vin = "V", name = "C", model = "M", isEv = true, rangeMi = 181, rangeMiExact = 181.0)
        assertEquals("181 mi", glanceValue(car, metric = false))
        assertEquals("291 km", glanceValue(car, metric = true))
    }

    @Test fun `a known lock state stays the value`() {
        val car = VehicleSnapshot(vin = "V", name = "C", model = "M", isEv = true, locked = true, rangeMi = 181)
        assertEquals("Locked", glanceValue(car, metric = false))
    }

    @Test fun `a car that said nothing is a dash`() {
        assertEquals("-", glanceValue(VehicleSnapshot(vin = "V", name = "C", model = "M", isEv = true), metric = false))
    }
}

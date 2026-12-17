package com.bloo.bluelink.wear

import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.data.VehicleSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals

/** The watch gets the phone's own (capability-aware) caps, and only an old snapshot falls back. */
class WatchComfortCapsTest {
    private fun car(vin: String, caps: String?) =
        VehicleSnapshot(vin = vin, name = "Car", model = "EV6", isEv = true, comfortCaps = caps)

    @Test fun `the snapshot's own caps win, without re-reading the settings`() {
        var asked = false
        val out = watchComfortCaps(listOf(car("V", "101010101"))) { asked = true; SeatConfig(driverHeat = false) }
        assertEquals(mapOf("V" to "101010101"), out)
        assertEquals(false, asked, "a snapshot that already carries them must not be recomputed")
    }

    @Test fun `an older snapshot falls back to the saved seat settings`() {
        // driver heat, passenger heat, rear-left heat and the wheel: 1 0 1 0 1 0 0 0 1.
        val out = watchComfortCaps(listOf(car("V", null))) { SeatConfig(driverHeat = true, rearLeftHeat = true, steeringWheel = true) }
        assertEquals(mapOf("V" to "101010001"), out)
    }

    @Test fun `each car gets its own`() {
        val out = watchComfortCaps(listOf(car("A", "111111111"), car("B", null))) { SeatConfig() }
        assertEquals(setOf("A", "B"), out.keys)
        assertEquals("111111111", out["A"])
        assertEquals("101000000", out["B"], "the default settings: front heat only")
    }
}

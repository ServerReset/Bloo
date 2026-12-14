package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The one powertrain rule: the user's per-VIN override wins, then the car's own flag. */
class PowertrainRulesTest {
    private fun car(isEv: Boolean) = Vehicle(
        vin = "V1", regId = "r", name = "Car", model = "m",
        generation = "g", brandIndicator = "H", isEv = isEv,
    )

    @Test fun `without an override the car's own flag decides`() {
        assertEquals(Powertrain.EV, resolvePowertrain(car(isEv = true), override = null))
        assertEquals(Powertrain.GAS, resolvePowertrain(car(isEv = false), override = null))
    }

    @Test fun `the override wins over the car's flag`() {
        assertEquals(Powertrain.PHEV, resolvePowertrain(car(isEv = false), override = Powertrain.PHEV))
        assertEquals(Powertrain.GAS, resolvePowertrain(car(isEv = true), override = Powertrain.GAS))
    }

    @Test fun `a drive battery means EV or plug-in hybrid`() {
        val ev = car(isEv = true)
        val gas = car(isEv = false)
        assertTrue(batteryOf(ev, emptyMap()))
        assertFalse(batteryOf(gas, emptyMap()))
        assertTrue(batteryOf(gas, mapOf(gas.vin to Powertrain.PHEV)))
        assertFalse(batteryOf(gas, mapOf(gas.vin to Powertrain.HYBRID)))
    }

    @Test fun `fuel is everything but a pure EV`() {
        val ev = car(isEv = true)
        val gas = car(isEv = false)
        assertFalse(fuelOf(ev, emptyMap()))
        assertTrue(fuelOf(gas, emptyMap()))
        assertTrue(fuelOf(gas, mapOf(gas.vin to Powertrain.PHEV)))
        // Even an EV-flagged car burns fuel if the user says it is gas.
        assertTrue(fuelOf(ev, mapOf(ev.vin to Powertrain.GAS)))
    }

    @Test fun `the platform choice is consulted first and the yes-no follows it`() {
        val v = car(isEv = true)
        val choices = mapOf(v.vin to VehiclePlatform.GEN5W)
        assertEquals(VehiclePlatform.GEN5W, platformFor(v, choices))
        assertTrue(isGen5WFor(v, choices))
        val other = mapOf(v.vin to VehiclePlatform.CCNC)
        assertFalse(isGen5WFor(v, other))
    }
}

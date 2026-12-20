package com.bloo.bluelink.ui

import com.bloo.bluelink.data.Powertrain
import com.bloo.bluelink.data.powertrainLabelFor
import com.bloo.bluelink.data.Vehicle
import kotlin.test.Test
import kotlin.test.assertEquals

/** The powertrain word shown in the UI follows the same rule as the gating: the override wins, then the car's flag. */
class PowertrainLabelTest {
    private fun car(isEv: Boolean) = Vehicle(
        vin = "V1", regId = "r", name = "Car", model = "m",
        generation = "g", brandIndicator = "H", isEv = isEv,
    )

    @Test fun `without an override the car's flag names it`() {
        assertEquals("EV", powertrainLabelFor(car(isEv = true), emptyMap()))
        assertEquals("Gas", powertrainLabelFor(car(isEv = false), emptyMap()))
    }

    @Test fun `the override wins, whatever the car says`() {
        assertEquals("PHEV", powertrainLabelFor(car(isEv = false), mapOf("V1" to Powertrain.PHEV)))
        assertEquals("Hybrid", powertrainLabelFor(car(isEv = true), mapOf("V1" to Powertrain.HYBRID)))
        assertEquals("Gas", powertrainLabelFor(car(isEv = true), mapOf("V1" to Powertrain.GAS)))
    }

    @Test fun `another car's override does not leak`() {
        assertEquals("Gas", powertrainLabelFor(car(isEv = false), mapOf("OTHER" to Powertrain.EV)))
    }
}

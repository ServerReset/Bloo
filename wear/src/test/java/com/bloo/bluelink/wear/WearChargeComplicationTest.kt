package com.bloo.bluelink.wear

import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.wear.chargeComplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The charge complication reads the car's percent, and says nothing when the car has none. */
class WearChargeComplicationTest {
    private fun car(pct: Int?) = VehicleSnapshot(vin = "V", name = "My Car", model = "M", isEv = true, percent = pct)

    @Test
    fun showsThePercent() {
        assertEquals("72%", chargeComplication(car(72), WearStringsEn)?.first)
    }

    @Test
    fun speaksTheCarAndTheCharge() {
        val spoken = chargeComplication(car(72), WearStringsEn)?.second.orEmpty()
        assertEquals(true, spoken.contains("My Car") && spoken.contains("72%"), spoken)
    }

    @Test
    fun noChargeMeansNoData() {
        assertNull(chargeComplication(car(null), WearStringsEn))
    }
}

package com.bloo.bluelink.ui

import com.bloo.bluelink.data.CLIMATE_TEMP_RANGE_F
import com.bloo.bluelink.data.ambientFahrenheit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The temperature a phrase asks for, in Fahrenheit: superlatives, units, the metric default and clamping. */
class ClimateTemperatureTest {
    @Test fun `superlatives resolve to the ends`() {
        assertEquals(CLIMATE_TEMP_RANGE_F.first, parseClimateTemperature("coldest", metric = false))
        assertEquals(CLIMATE_TEMP_RANGE_F.last, parseClimateTemperature("warmest", metric = false))
        assertEquals(CLIMATE_TEMP_RANGE_F.last, parseClimateTemperature("full heat", metric = false))
    }

    @Test fun `at and to name a temperature`() {
        assertEquals(72, parseClimateTemperature("start climate at 72", metric = false))
        assertEquals(72, parseClimateTemperature("set it to 72", metric = false))
    }

    @Test fun `degrees names a temperature too`() {
        assertEquals(80, parseClimateTemperature("80 degrees", metric = false))
    }

    @Test fun `an explicit unit wins over the metric setting`() {
        assertEquals(72, parseClimateTemperature("72f", metric = true))
        assertEquals(ambientFahrenheit(22.0), parseClimateTemperature("22c", metric = false))
    }

    @Test fun `no unit follows the metric setting`() {
        assertEquals(ambientFahrenheit(22.0), parseClimateTemperature("at 22", metric = true))
        // 22 as Fahrenheit is below the range, so it clamps.
        assertEquals(CLIMATE_TEMP_RANGE_F.first, parseClimateTemperature("at 22", metric = false))
    }

    @Test fun `a temperature outside the range clamps`() {
        assertEquals(CLIMATE_TEMP_RANGE_F.last, parseClimateTemperature("at 100", metric = false))
        assertEquals(CLIMATE_TEMP_RANGE_F.first, parseClimateTemperature("at 40", metric = false))
    }

    @Test fun `no temperature is null`() {
        assertNull(parseClimateTemperature("start the climate", metric = false))
        assertNull(parseClimateTemperature("at degrees", metric = false))
    }
}

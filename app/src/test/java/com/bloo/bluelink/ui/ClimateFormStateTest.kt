package com.bloo.bluelink.ui

import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.ClimateSync
import com.bloo.bluelink.data.DEFAULT_CLIMATE_DURATION_MIN
import com.bloo.bluelink.data.DEFAULT_CLIMATE_TEMP_F
import com.bloo.bluelink.data.SeatLevel
import com.bloo.bluelink.data.WheelHeatLevel
import kotlin.test.Test
import kotlin.test.assertEquals

/** The editable climate state the pebble and the preset editor share: its defaults, and both ways it is filled. */
class ClimateFormStateTest {
    @Test fun `a new form starts at the app's climate defaults`() {
        val f = ClimateFormState()
        assertEquals(DEFAULT_CLIMATE_TEMP_F, f.tempF)
        assertEquals(DEFAULT_CLIMATE_DURATION_MIN, f.duration)
        assertEquals(SeatLevel.OFF, f.driver)
        assertEquals(WheelHeatLevel.OFF, f.steeringHeat)
    }

    @Test fun `loading a request and reading it back is the same request`() {
        val r = ClimateRequest(
            tempF = 74, defrost = true, durationMinutes = 20,
            steeringWheelHeat = WheelHeatLevel.LOW, seatFrontLeft = SeatLevel.MED_HEAT, seatRearRight = SeatLevel.HIGH_COOL,
        )
        assertEquals(r, ClimateFormState(r).toRequest())
    }

    @Test fun `a live draft maps the car's raw api levels to the form's levels`() {
        val f = ClimateFormState()
        f.loadSync(ClimateSync(tempF = 68, durationMinutes = 5, defrost = true, steering = 1, seatFrontLeft = 8, seatRearLeft = 3))
        assertEquals(68, f.tempF)
        assertEquals(5, f.duration)
        assertEquals(true, f.defrost)
        assertEquals(WheelHeatLevel.LOW, f.steeringHeat)
        assertEquals(SeatLevel.HIGH_HEAT, f.driver)
        assertEquals(SeatLevel.LOW_COOL, f.rearLeft)
        // A seat the draft does not report is off, not left at whatever the form held.
        assertEquals(SeatLevel.OFF, f.passenger)
    }
}

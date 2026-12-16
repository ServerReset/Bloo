package com.bloo.bluelink.ui

import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.SeatLevel
import com.bloo.bluelink.data.SmartComfort
import com.bloo.bluelink.data.WheelHeatLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The request a smart start builds: the plan's target, and the weather's comfort where it knows it. */
class SmartStartRequestTest {
    private val base = ClimateRequest(
        tempF = 70, defrost = true, durationMinutes = 10, steeringWheelHeat = WheelHeatLevel.LOW,
        seatFrontLeft = SeatLevel.LOW_HEAT,
    )
    private val comfort = SmartComfort(
        seatDriver = SeatLevel.HIGH_HEAT, seatPassenger = SeatLevel.MED_COOL, seatRearLeft = SeatLevel.OFF,
        seatRearRight = SeatLevel.LOW_COOL, wheel = WheelHeatLevel.HIGH, defrost = true, reasons = emptyList(),
    )

    @Test fun `without weather the plan's target is set, the seats kept, and no defrost`() {
        val r = smartStartRequest(base, target = 74, comfort = null)
        assertEquals(74, r.tempF)
        assertEquals(SeatLevel.LOW_HEAT, r.seatFrontLeft, "the base seat is kept")
        assertEquals(WheelHeatLevel.LOW, r.steeringWheelHeat)
        // Deliberate: a start with no weather does not defrost, even when the base request did.
        assertFalse(r.defrost)
    }

    @Test fun `with weather every comfort choice wins`() {
        val r = smartStartRequest(base, target = 68, comfort = comfort)
        assertEquals(68, r.tempF)
        assertEquals(SeatLevel.HIGH_HEAT, r.seatFrontLeft)
        assertEquals(SeatLevel.MED_COOL, r.seatFrontRight)
        assertEquals(SeatLevel.OFF, r.seatRearLeft)
        assertEquals(SeatLevel.LOW_COOL, r.seatRearRight)
        assertEquals(WheelHeatLevel.HIGH, r.steeringWheelHeat)
        assertEquals(true, r.defrost)
        assertEquals(10, r.durationMinutes, "the plan does not change how long it runs")
    }
}

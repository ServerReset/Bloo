package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals

/** The one-line summary of a saved climate preset, worded alike on the phone and the watch. */
class ClimatePresetDetailTest {
    private fun req(
        tempF: Int = 72,
        defrost: Boolean = false,
        seat: SeatLevel = SeatLevel.OFF,
        wheel: WheelHeatLevel = WheelHeatLevel.OFF,
    ) = ClimateRequest(
        tempF = tempF, defrost = defrost, durationMinutes = 10,
        steeringWheelHeat = wheel,
        seatFrontLeft = seat, seatFrontRight = seat, seatRearLeft = seat, seatRearRight = seat,
    )

    @Test fun `just the temperature when nothing else is set`() {
        assertEquals("72°", climatePresetDetail(req(), fahrenheit = true))
    }

    @Test fun `defrost, heat, cool and wheel each add their word`() {
        assertEquals("72° · Defrost", climatePresetDetail(req(defrost = true), fahrenheit = true))
        assertEquals("72° · Heat", climatePresetDetail(req(seat = SeatLevel.MED_HEAT), fahrenheit = true))
        assertEquals("72° · Cool", climatePresetDetail(req(seat = SeatLevel.LOW_COOL), fahrenheit = true))
        assertEquals("72° · Wheel", climatePresetDetail(req(wheel = WheelHeatLevel.LOW), fahrenheit = true))
    }

    @Test fun `the parts keep their order`() {
        val all = req(defrost = true, seat = SeatLevel.HIGH_HEAT, wheel = WheelHeatLevel.HIGH)
        assertEquals("72° · Defrost · Heat · Wheel", climatePresetDetail(all, fahrenheit = true))
    }

    @Test fun `heat and cool are each said once for the whole cabin`() {
        val mixed = req(seat = SeatLevel.HIGH_HEAT).copy(seatFrontRight = SeatLevel.LOW_COOL)
        assertEquals("72° · Heat · Cool", climatePresetDetail(mixed, fahrenheit = true))
    }

    @Test fun `the temperature follows the unit setting`() {
        assertEquals("72°", climatePresetTemp(req(tempF = 72), fahrenheit = true))
        assertEquals("22°", climatePresetTemp(req(tempF = 72), fahrenheit = false))
    }
}

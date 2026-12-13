package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertEquals

/** The request-vs-smart-comfort comparison: the levels on smart's scale, and whether the request differs from auto. */
class SmartComfortCompareTest {
    private val auto = SmartComfort(
        seatDriver = SeatLevel.MED_HEAT, seatPassenger = SeatLevel.LOW_HEAT,
        seatRearLeft = SeatLevel.OFF, seatRearRight = SeatLevel.OFF,
        wheel = WheelHeatLevel.LOW, defrost = true, reasons = emptyList(),
    )

    private fun req(
        seat: SeatLevel = SeatLevel.OFF, wheel: WheelHeatLevel = WheelHeatLevel.OFF,
        defrost: Boolean = false, tempF: Int = 72,
    ) = ClimateRequest(
        tempF = tempF, defrost = defrost, durationMinutes = 10,
        steeringWheelHeat = wheel,
        seatFrontLeft = seat, seatFrontRight = seat, seatRearLeft = seat, seatRearRight = seat,
    )

    @Test fun `heat levels map onto the smart scale in heat mode`() {
        val levels = comfortLevelsOf(req(seat = SeatLevel.HIGH_HEAT), SmartClimateMode.HEAT)
        assertEquals(6, levels.size)
        assertEquals(3, levels[0]) // HIGH_HEAT is api 8, so 8 - 5
        assertEquals(0, levels[4]) // wheel off
    }

    @Test fun `cool levels map onto the smart scale in cool mode`() {
        val levels = comfortLevelsOf(req(seat = SeatLevel.HIGH_COOL), SmartClimateMode.COOL)
        assertEquals(3, levels[0]) // HIGH_COOL is api 5, so 5 - 2
    }

    @Test fun `a seat heating in cool mode reads as nothing`() {
        val levels = comfortLevelsOf(req(seat = SeatLevel.HIGH_HEAT), SmartClimateMode.COOL)
        assertEquals(0, levels[0])
    }

    @Test fun `wheel and defrost take the last two slots`() {
        val levels = comfortLevelsOf(
            req(wheel = WheelHeatLevel.HIGH, defrost = true),
            SmartClimateMode.HOLD,
        )
        assertEquals(2, levels[4])
        assertEquals(1, levels[5])
    }

    @Test fun `a request matching auto does not differ`() {
        val base = req()
        val matching = autoComfortRequest(base, target = 74, auto = auto)
        assertFalse(differsFromAuto(matching, auto, SmartClimateMode.HEAT, target = 74))
    }

    @Test fun `changing one comfort setting differs`() {
        val base = req()
        val manual = autoComfortRequest(base, target = 74, auto = auto).copy(seatFrontLeft = SeatLevel.HIGH_COOL)
        assertTrue(differsFromAuto(manual, auto, SmartClimateMode.HEAT, target = 74))
    }

    @Test fun `a manual seat switch is off when off, smart when it knows, else medium by mode`() {
        assertEquals(SeatLevel.OFF, manualSeat(on = false, auto = SeatLevel.HIGH_HEAT, SmartClimateMode.HEAT, heatCap = true, coolCap = true))
        assertEquals(SeatLevel.HIGH_HEAT, manualSeat(on = true, auto = SeatLevel.HIGH_HEAT, SmartClimateMode.HEAT, heatCap = true, coolCap = true))
        assertEquals(SeatLevel.MED_HEAT, manualSeat(on = true, auto = SeatLevel.OFF, SmartClimateMode.HEAT, heatCap = true, coolCap = true))
        assertEquals(SeatLevel.MED_COOL, manualSeat(on = true, auto = null, SmartClimateMode.COOL, heatCap = true, coolCap = true))
        assertEquals(SeatLevel.OFF, manualSeat(on = true, auto = null, SmartClimateMode.COOL, heatCap = false, coolCap = false))
    }

    @Test fun `any seat on means one seat is not off`() {
        val allOff = auto.copy(
            seatDriver = SeatLevel.OFF, seatPassenger = SeatLevel.OFF,
            seatRearLeft = SeatLevel.OFF, seatRearRight = SeatLevel.OFF,
        )
        assertFalse(allOff.anySeatOn)
        assertTrue(allOff.copy(seatRearRight = SeatLevel.LOW_HEAT).anySeatOn)
        assertTrue(auto.anySeatOn)
    }
}

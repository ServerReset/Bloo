package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals

/** The Canada climate command's seat codes are the car's own 0-8 codes, not a re-scaled scale. */
class CanadaSeatCodeTest {
    @Test fun `every level keeps the code the car reports`() {
        assertEquals(0, canadaSeatCode(SeatLevel.OFF))
        assertEquals(6, canadaSeatCode(SeatLevel.LOW_HEAT))
        assertEquals(7, canadaSeatCode(SeatLevel.MED_HEAT))
        assertEquals(8, canadaSeatCode(SeatLevel.HIGH_HEAT))
        assertEquals(3, canadaSeatCode(SeatLevel.LOW_COOL))
        assertEquals(4, canadaSeatCode(SeatLevel.MED_COOL))
        assertEquals(5, canadaSeatCode(SeatLevel.HIGH_COOL))
    }
}

package com.bloo.bluelink.ui

import com.bloo.bluelink.data.SeatLevel
import com.bloo.bluelink.ui.strings.StringsEn
import kotlin.test.Test
import kotlin.test.assertEquals

/** How many levels each seat really offers: the front row three each way, rear heat a single on, and the car's report wins. */
class SeatLevelsTest {
    @Test fun `the front row steps three each way`() {
        assertEquals(3, heatSteps(available = true, rear = false, reported = null))
        assertEquals(3, coolSteps(available = true, reported = null))
    }

    @Test fun `a rear heated seat is a single on`() {
        assertEquals(1, heatSteps(available = true, rear = true, reported = null))
    }

    @Test fun `a seat that is not there has no levels`() {
        assertEquals(0, heatSteps(available = false, rear = false, reported = null))
        assertEquals(0, coolSteps(available = false, reported = null))
    }

    @Test fun `what the car reports is never hidden`() {
        // A rear seat the car reports at medium heat keeps its second step under the single-level assumption.
        assertEquals(2, heatSteps(available = true, rear = true, reported = SeatLevel.MED_HEAT.apiValue))
        assertEquals(3, heatSteps(available = true, rear = true, reported = SeatLevel.HIGH_HEAT.apiValue))
        // A cooling report only counts for cooling.
        assertEquals(1, heatSteps(available = true, rear = true, reported = SeatLevel.HIGH_COOL.apiValue))
        assertEquals(3, coolSteps(available = true, reported = SeatLevel.HIGH_COOL.apiValue))
    }

    @Test fun `a single level seat reads On, not a level it lacks`() {
        // The slider and the running summary both read a seat through this.
        assertEquals("On", seatReadout(SeatLevel.LOW_HEAT, heatSteps = 1, coolSteps = 0, StringsEn))
        assertEquals("Med heat", seatReadout(SeatLevel.MED_HEAT, heatSteps = 3, coolSteps = 3, StringsEn))
        assertEquals("On", seatReadout(SeatLevel.HIGH_COOL, heatSteps = 3, coolSteps = 1, StringsEn))
        assertEquals("Off", seatReadout(SeatLevel.OFF, heatSteps = 1, coolSteps = 0, StringsEn))
    }
}

package com.bloo.bluelink.ui

import com.bloo.bluelink.data.SeatLevel
import kotlin.test.Test
import kotlin.test.assertEquals

/** The seat scale stays inside what a seat really has: a single-level rear seat is on or off, the front row steps three. */
class SeatScaleTest {
    @Test fun `a single level seat has only on`() {
        assertEquals(SeatLevel.LOW_HEAT, SeatScale.levelOf(1, heatMax = 1))
        // Asking for more than it has clamps to its one level, never a level it lacks.
        assertEquals(SeatLevel.LOW_HEAT, SeatScale.levelOf(3, heatMax = 1))
        assertEquals(SeatLevel.LOW_COOL, SeatScale.levelOf(-3, coolMax = 1))
    }

    @Test fun `three levels keep every step`() {
        assertEquals(SeatLevel.LOW_HEAT, SeatScale.levelOf(1))
        assertEquals(SeatLevel.MED_HEAT, SeatScale.levelOf(2))
        assertEquals(SeatLevel.HIGH_HEAT, SeatScale.levelOf(3))
        assertEquals(SeatLevel.HIGH_COOL, SeatScale.levelOf(-3))
        assertEquals(SeatLevel.OFF, SeatScale.levelOf(0))
    }

    @Test fun `a seat without cooling never cools`() {
        // The slider can't reach it, but a stale saved level or a preset must not index a direction the seat lacks.
        assertEquals(SeatLevel.OFF, SeatScale.levelOf(-1, coolMax = 0))
        assertEquals(SeatLevel.OFF, SeatScale.levelOf(-3, heatMax = 1, coolMax = 0))
    }

    @Test fun `a level keeps its step whichever levels a seat has`() {
        assertEquals(1, SeatScale.stepOf(SeatLevel.LOW_HEAT))
        assertEquals(3, SeatScale.stepOf(SeatLevel.HIGH_HEAT))
        assertEquals(-3, SeatScale.stepOf(SeatLevel.HIGH_COOL))
        assertEquals(0, SeatScale.stepOf(SeatLevel.OFF))
    }
}

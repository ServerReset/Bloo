package com.bloo.bluelink.ui

import com.bloo.bluelink.data.CLIMATE_TEMP_RANGE_F
import com.bloo.bluelink.data.CarCommandIds
import com.bloo.bluelink.data.VehicleCommandRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What a free-form phrase turns into: the command, its argument and the label, in priority order. */
class ParseVehicleCommandTest {
    @Test fun `locking and unlocking, unlock first because it contains lock`() {
        assertEquals(CarCommandIds.LOCK, parseVehicleCommand("lock the car")?.cmd)
        assertEquals(CarCommandIds.UNLOCK, parseVehicleCommand("unlock the car")?.cmd)
        assertEquals(CarCommandIds.UNLOCK, parseVehicleCommand("open the doors")?.cmd)
    }

    @Test fun `opening the companion app is not a car command`() {
        assertEquals("open_app", parseVehicleCommand("open bluelink")?.cmd)
        assertEquals("open_app", parseVehicleCommand("open the app")?.cmd)
    }

    @Test fun `matching ignores case`() {
        assertEquals(CarCommandIds.LOCK, parseVehicleCommand("LOCK THE CAR")?.cmd)
    }

    @Test fun `smart climate is asked for by name`() {
        val smart = parseVehicleCommand("start smart climate")
        assertEquals(CarCommandIds.CLIMATE_ON, smart?.cmd)
        assertEquals("smart", smart?.climateTarget)
    }

    @Test fun `climate starts plain or at a temperature`() {
        assertEquals("default", parseVehicleCommand("start the climate")?.climateTarget)
        val atTemp = parseVehicleCommand("start the climate at 72")
        assertEquals(CarCommandIds.CLIMATE_ON, atTemp?.cmd)
        assertEquals(VehicleCommandRunner.TEMP_PREFIX + "72", atTemp?.climateTarget)
        assertTrue(atTemp!!.label.contains("72"), atTemp.label)
    }

    @Test fun `climate stops on the off phrasing`() {
        assertEquals(CarCommandIds.CLIMATE_OFF, parseVehicleCommand("stop the climate")?.cmd)
        assertEquals(CarCommandIds.CLIMATE_OFF, parseVehicleCommand("turn off the ac")?.cmd)
        assertEquals(CarCommandIds.CLIMATE_OFF, parseVehicleCommand("climate is off")?.cmd)
    }

    @Test fun `defrost is a full-heat climate start unless stopped`() {
        val defrost = parseVehicleCommand("defrost the car")
        assertEquals(CarCommandIds.CLIMATE_ON, defrost?.cmd)
        assertEquals(
            VehicleCommandRunner.TEMP_PREFIX + CLIMATE_TEMP_RANGE_F.last + VehicleCommandRunner.DEFROST_SUFFIX,
            defrost?.climateTarget,
        )
        // Negation blocks the defrost branch, and "stop defrost" is no other command.
        assertNull(parseVehicleCommand("stop defrost"))
    }

    @Test fun `a charge limit needs a percent in range`() {
        val limit = parseVehicleCommand("set the charge limit to 80")
        assertEquals("charge_limit", limit?.cmd)
        assertEquals("80", limit?.climateTarget)
        assertNull(parseVehicleCommand("set the charge limit to 200"))
    }

    @Test fun `lights, horn and charging`() {
        assertEquals(CarCommandIds.LIGHTS, parseVehicleCommand("flash the lights")?.cmd)
        assertEquals(CarCommandIds.HORN, parseVehicleCommand("honk the horn")?.cmd)
        assertEquals(CarCommandIds.CHARGE_OFF, parseVehicleCommand("stop charging")?.cmd)
        assertEquals(CarCommandIds.CHARGE_ON, parseVehicleCommand("start charging")?.cmd)
    }

    @Test fun `a bare heat verb with a temperature starts climate`() {
        val heat = parseVehicleCommand("heat the car to 80")
        assertEquals(CarCommandIds.CLIMATE_ON, heat?.cmd)
        assertEquals(VehicleCommandRunner.TEMP_PREFIX + "80", heat?.climateTarget)
    }

    @Test fun `a clock time schedules a lock but not a climate start`() {
        val scheduled = parseVehicleCommand("lock the car at 6")
        assertEquals(CarCommandIds.LOCK, scheduled?.cmd)
        assertTrue(scheduled?.atMinute != null)
        assertNull(parseVehicleCommand("start the climate at 6")?.atMinute)
    }

    @Test fun `an unrelated phrase is no command`() {
        assertNull(parseVehicleCommand("hello there"))
    }
}

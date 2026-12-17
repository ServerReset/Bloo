package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The seat-config probe's log line: seat fields when Kia sends any, else the reply's shape -- never a value. */
class SeatProbeTest {
    private fun info(json: String) = Json.parseToJsonElement(json).jsonObject

    @Test fun `seat fields are logged with their values`() {
        val line = seatProbeLine(info("""{"vehicleConfig":{"seatHeatCoolOption":{"driverSeat":1}}}"""))
        assertEquals("vehicleConfig.seatHeatCoolOption.driverSeat=1", line)
    }

    @Test fun `a heat-cool option in the config section counts even when Kia doesn't say seat`() {
        val line = seatProbeLine(info("""{"vehicleConfig":{"heatCoolOption":{"driverHeat":1},"rearVent":0}}"""))
        assertEquals("vehicleConfig.heatCoolOption.driverHeat=1, vehicleConfig.rearVent=0", line)
    }

    @Test fun `heat outside the config section is not mistaken for a seat`() {
        val line = seatProbeLine(info("""{"vehicleStatus":{"climate":{"heatingAccessory":{"steeringWheel":1}}}}"""))
        assertTrue(line.startsWith("no seat-named field; the reply's fields: "), line)
        assertFalse("steeringWheel=1" in line, "a name may be listed, its value never: $line")
    }

    @Test fun `with no seat field the shape is logged, and no value`() {
        // Not a heat/cool/vent name: those count as seat options inside the config section now (see the test above).
        val line = seatProbeLine(info("""{"vehicleConfig":{"remoteStartOption":1,"vehicle":{"trim":"GT"}},"secretField":"SECRET"}"""))
        assertTrue(line.startsWith("no seat-named field; the reply's fields: "), line)
        assertTrue("vehicleConfig.remoteStartOption" in line, line)
        assertTrue("vehicleConfig.vehicle.trim" in line, line)
        // The names are logged, the values never are.
        assertFalse("GT" in line, line)
        assertFalse("SECRET" in line, line)
        assertFalse("=1" in line, line)
    }

    @Test fun `an empty reply says so`() {
        assertEquals("no seat-named field; the reply's fields: none", seatProbeLine(info("{}")))
    }

    @Test fun `the key walk names arrays by index and stops at the limit`() {
        val el = Json.parseToJsonElement("""{"a":{"b":1,"c":[2,3]}}""")
        assertEquals(listOf("a.b", "a.c[0]", "a.c[1]"), keyPaths(el))
        assertEquals(listOf("a.b"), keyPaths(el, limit = 1))
    }
}

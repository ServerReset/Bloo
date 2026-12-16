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

    @Test fun `with no seat field the shape is logged, and no value`() {
        val line = seatProbeLine(info("""{"vehicleConfig":{"heatCoolOption":1,"vehicle":{"trim":"GT"}},"secretField":"SECRET"}"""))
        assertTrue(line.startsWith("no seat-named field; the reply's fields: "), line)
        assertTrue("vehicleConfig.heatCoolOption" in line, line)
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

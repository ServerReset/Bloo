package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * [chargingDump]: the once-per-session diagnostic that flattens an EV status to name=value pairs
 * so an unknown charging-power field can be found in a field log. The flattening (dotted object
 * paths, indexed arrays, the pair limit) is the whole point of the probe, so it is pinned here.
 */
class ChargingPowerProbeTest {

    private fun dump(json: String, limit: Int = 120) = chargingDump(Json.parseToJsonElement(json), limit)

    @Test fun flattensFlatObjects() {
        assertEquals(listOf("a=1", "b=x", "c=true"), dump("{\"a\":1,\"b\":\"x\",\"c\":true}"))
    }

    @Test fun nestedObjectsAndArraysGetDottedAndIndexedPaths() {
        assertEquals(
            listOf("ev.soc=80", "ev.arr[0]=1", "ev.arr[1]=2"),
            dump("{\"ev\":{\"soc\":80,\"arr\":[1,2]}}"),
        )
    }

    @Test fun nullsShowAsNullAndAbsentInputIsEmpty() {
        assertEquals(listOf("a=null"), dump("{\"a\":null}"))
        assertTrue(chargingDump(null).isEmpty())
        assertTrue(dump("{}").isEmpty())
    }

    @Test fun theLimitStopsTheWalk() {
        assertEquals(listOf("a=1", "b=2", "c=3"), dump("{\"a\":1,\"b\":2,\"c\":3,\"d\":4,\"e\":5}", limit = 3))
    }
}

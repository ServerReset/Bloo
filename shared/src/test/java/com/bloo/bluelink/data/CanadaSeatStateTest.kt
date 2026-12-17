package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Where a Canada status keeps its seats: the flat field, or the newer info block. */
class CanadaSeatStateTest {
    private fun obj(json: String) = Json.parseToJsonElement(json).jsonObject

    @Test fun `the flat field is read first`() {
        val vs = obj("""{"seatHeaterVentState":{"flSeatHeatState":8,"frSeatHeatState":7,"rlSeatHeatState":6,"rrSeatHeatState":0},
                        "seatHeaterVentInfo":{"drvSeatHeatState":1}}""")
        assertEquals(SeatHeaterVentState(8, 7, 6, 0), seatStateFrom(vs))
    }

    @Test fun `the newer info block is the fallback`() {
        val vs = obj("""{"seatHeaterVentInfo":{"drvSeatHeatState":6,"astSeatHeatState":3,"rlSeatHeatState":8,"rrSeatHeatState":5}}""")
        assertEquals(SeatHeaterVentState(6, 3, 8, 5), seatStateFrom(vs))
    }

    @Test fun `neither reported is unknown`() {
        assertNull(seatStateFrom(obj("""{"airCtrl":true}""")))
    }
}

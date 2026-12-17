package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The EU status's seats and wheel come from the GSPA cabin tree. */
class EuSeatStateTest {
    private fun obj(json: String) = Json.parseToJsonElement(json).jsonObject

    @Test fun `seats are read from the cabin rows`() {
        val cabin = obj(
            """{"Seat":{"Row1":{"Driver":{"Climate":{"State":7}},"Passenger":{"Climate":{"State":3}}},
                "Row2":{"Left":{"Climate":{"State":8}},"Right":{"Climate":{"State":0}}}}}""",
        )
        assertEquals(SeatHeaterVentState(7, 3, 8, 0), gspaSeatState(cabin))
    }

    @Test fun `a cabin with no seat state says unknown`() {
        assertNull(gspaSeatState(obj("""{"Door":{"Row1":{"Driver":{"Lock":0}}}}""")))
        assertNull(gspaSeatState(null))
    }

    @Test fun `a partially reported car keeps the missing seats unknown`() {
        val cabin = obj("""{"Seat":{"Row1":{"Driver":{"Climate":{"State":6}}}}}""")
        assertEquals(SeatHeaterVentState(6, null, null, null), gspaSeatState(cabin))
    }
}

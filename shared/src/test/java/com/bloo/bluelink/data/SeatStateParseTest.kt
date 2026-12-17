package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The seats a Kia USA reply reports: Kia's own climate block, and Hyundai's flat shape where it is still sent. */
class SeatStateParseTest {
    private fun obj(json: String) = Json.parseToJsonElement(json).jsonObject

    @Test fun `Kia's nested seat block is found and maps to the app's levels`() {
        val vs = obj(
            """{"climate":{"airCtrl":true,"heatVentSeat":{
                "driverSeat":{"heatVentType":1,"heatVentLevel":4},
                "passengerSeat":{"heatVentType":2,"heatVentLevel":2},
                "rearLeftSeat":{"heatVentType":0,"heatVentLevel":1},
                "rearRightSeat":{"heatVentType":1,"heatVentLevel":3}}}}""",
        )
        val seats = seatStateSource(vs)!!
        assertEquals(SeatHeaterVentState(8, 3, 0, 7), parsedSeatState(seats))
    }

    @Test fun `the flat Hyundai field wins where a car still sends it`() {
        val vs = obj(
            """{"seatHeaterVentState":{"flSeatHeatState":2,"frSeatHeatState":6},
                "climate":{"heatVentSeat":{"driverSeat":{"heatVentType":1,"heatVentLevel":4}}}}""",
        )
        assertEquals(SeatHeaterVentState(flSeatHeatState = 2, frSeatHeatState = 6), parsedSeatState(seatStateSource(vs)!!))
    }

    @Test fun `a reply with neither says unknown`() {
        assertNull(seatStateSource(obj("""{"climate":{"airCtrl":true}}""")))
        assertNull(seatStateSource(null))
    }

    @Test fun `each seat is read from whichever shape the reply has`() {
        // A mixed reply (Kia adding a flat field beside its own, or a shape change mid-way) loses nothing:
        // the flat code wins where present, the nested numbers fill the rest.
        val mixed = obj(
            """{"flSeatHeatState":1,"driverSeat":{"heatVentType":1,"heatVentLevel":4},
                "passengerSeat":{"heatVentType":2,"heatVentLevel":3}}""",
        )
        assertEquals(SeatHeaterVentState(flSeatHeatState = 1, frSeatHeatState = 4), parsedSeatState(mixed))
    }

    @Test fun `the heat-vent numbers are the request's own encoding`() {
        assertEquals(8, seatLevelFromApi(1, 4))
        assertEquals(7, seatLevelFromApi(1, 3))
        assertEquals(6, seatLevelFromApi(1, 2))
        assertEquals(5, seatLevelFromApi(2, 4))
        assertEquals(4, seatLevelFromApi(2, 3))
        assertEquals(3, seatLevelFromApi(2, 2))
        assertEquals(0, seatLevelFromApi(0, 1), "the one sample upstream saw on idle seats")
        assertNull(seatLevelFromApi(1, 1), "a level the command encoding never sends is unknown, not a guess")
        assertNull(seatLevelFromApi(null, null))
    }

    @Test fun `the log line names each seat with its numbers`() {
        val seats = obj("""{"driverSeat":{"heatVentType":1,"heatVentLevel":4},"rearLeftSeat":{"heatVentType":0,"heatVentLevel":1}}""")
        assertEquals(
            "seat states: driverSeat=heatVentType=1,heatVentLevel=4, rearLeftSeat=heatVentType=0,heatVentLevel=1; wheel=1",
            seatStateLog(seats, 1),
        )
        assertEquals("seat states: car reports none; wheel=0", seatStateLog(null, 0))
    }
}

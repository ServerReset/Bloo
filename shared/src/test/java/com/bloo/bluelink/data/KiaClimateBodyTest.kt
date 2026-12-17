package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Kia US climate body matches what Kia's own app sends. The seat encoding is pinned to the
 * payload Kia's owner portal was sniffed sending (kia_uvo#718): heat and vent share levels, and
 * higher levels count down the step.
 */
class KiaClimateBodyTest {
    private fun seat(actual: kotlinx.serialization.json.JsonElement) = Json.parseToJsonElement(actual.toString()).jsonObject

    private fun expected(type: Int, level: Int, step: Int) =
        Json.parseToJsonElement("""{"heatVentType":$type,"heatVentLevel":$level,"heatVentStep":$step}""").jsonObject

    @Test fun `heat levels match Kia's own encoding`() {
        assertEquals(expected(1, 2, 3), seat(seatSettings(SeatLevel.LOW_HEAT.apiValue)))
        assertEquals(expected(1, 3, 2), seat(seatSettings(SeatLevel.MED_HEAT.apiValue)))
        assertEquals(expected(1, 4, 1), seat(seatSettings(SeatLevel.HIGH_HEAT.apiValue)))
    }

    @Test fun `cool levels match Kia's own encoding`() {
        assertEquals(expected(2, 2, 3), seat(seatSettings(SeatLevel.LOW_COOL.apiValue)))
        assertEquals(expected(2, 3, 2), seat(seatSettings(SeatLevel.MED_COOL.apiValue)))
        assertEquals(expected(2, 4, 1), seat(seatSettings(SeatLevel.HIGH_COOL.apiValue)))
    }

    @Test fun `an off seat is Kia's own off`() {
        assertEquals(expected(0, 1, 0), seat(seatSettings(SeatLevel.OFF.apiValue)))
    }

    @Test fun `every seat is sent even when all are off`() {
        // Kia's app always sends all four: a seat left out keeps its old setting, so an all-off
        // request would never turn the seats off.
        val body = climateStartBody(ClimateRequest(tempF = 72, defrost = false, durationMinutes = 10))
        val seats = body["remoteClimate"]!!.jsonObject["heatVentSeat"]!!.jsonObject
        assertEquals(setOf("driverSeat", "passengerSeat", "rearLeftSeat", "rearRightSeat"), seats.keys)
        seats.values.forEach { assertEquals(expected(0, 1, 0), seat(it)) }
    }

    @Test fun `a seat that is on goes out with its level`() {
        val body = climateStartBody(
            ClimateRequest(
                tempF = 72, defrost = false, durationMinutes = 10,
                seatFrontLeft = SeatLevel.MED_HEAT, seatFrontRight = SeatLevel.HIGH_COOL,
            ),
        )
        val seats = body["remoteClimate"]!!.jsonObject["heatVentSeat"]!!.jsonObject
        assertEquals(expected(1, 3, 2), seat(seats["driverSeat"]!!))
        assertEquals(expected(2, 4, 1), seat(seats["passengerSeat"]!!))
    }

    @Test fun `the wheel level goes out as chosen, not inverted`() {
        fun accessory(level: WheelHeatLevel) = climateStartBody(
            ClimateRequest(tempF = 72, defrost = false, durationMinutes = 10, steeringWheelHeat = level),
        )["remoteClimate"]!!.jsonObject["heatingAccessory"]!!.jsonObject
        // 1 low, 2 high: the four US clients pass the chosen level through (one documents it).
        assertEquals(0, accessory(WheelHeatLevel.OFF)["steeringWheelStep"]!!.toString().toInt())
        assertEquals(1, accessory(WheelHeatLevel.LOW)["steeringWheelStep"]!!.toString().toInt())
        assertEquals(2, accessory(WheelHeatLevel.HIGH)["steeringWheelStep"]!!.toString().toInt())
        assertEquals(1, accessory(WheelHeatLevel.HIGH)["steeringWheel"]!!.toString().toInt(), "on is still 1")
    }

    @Test fun `the seat probe also asks for the feature section`() {
        // Two independent US clients note that Kia returns seat climate data only with BOTH
        // seatHeatCoolOption and vehicleFeature at "1".
        assertEquals("0", vehicleConfigRequest(seatProbe = false)["seatHeatCoolOption"]!!.toString().trim('"'))
        assertEquals("0", vehicleConfigRequest(seatProbe = false)["vehicleFeature"]!!.toString().trim('"'))
        assertEquals("1", vehicleConfigRequest(seatProbe = true)["seatHeatCoolOption"]!!.toString().trim('"'))
        assertEquals("1", vehicleConfigRequest(seatProbe = true)["vehicleFeature"]!!.toString().trim('"'))
    }

    @Test fun `the body keeps Kia's climate shape`() {
        val climate = climateStartBody(ClimateRequest(tempF = 90, defrost = true, durationMinutes = 10))["remoteClimate"]!!.jsonObject
        assertEquals("HIGH", climate["airTemp"]!!.jsonObject["value"]!!.toString().trim('"'))
        assertEquals(true, climate["airCtrl"].toString().toBoolean())
        assertEquals(false, climate["ventilationWarning"].toString().toBoolean())
        assertEquals(10, climate["ignitionOnDuration"]!!.jsonObject["value"].toString().toInt())
    }

    @Test fun `the seat probe indexes only seat-named fields`() {
        // What a probe report would show from a reply: every seat-named leaf with its path, nothing else.
        val info = Json.parseToJsonElement(
            """{"vehicleConfig":{"seatHeatCoolOption":{"driverSeat":{"heat":1},"passengerSeat":{"heat":0}}},"vehicleStatus":{"climate":{"airTemp":"72"}},"seatHeaterVentState":{"flSeatHeatState":3}}""",
        ).jsonObject
        assertEquals(
            listOf(
                "vehicleConfig.seatHeatCoolOption.driverSeat.heat=1",
                "vehicleConfig.seatHeatCoolOption.passengerSeat.heat=0",
                "seatHeaterVentState.flSeatHeatState=3",
            ),
            seatConfigPaths(info),
        )
    }

    @Test fun `the seat probe says nothing when Kia sends nothing seat-named`() {
        assertEquals(emptyList(), seatConfigPaths(Json.parseToJsonElement("""{"vehicleStatus":{"doorLock":true}}""").jsonObject))
    }
}

package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The Kia account vehicle-summary mapping (GitHub #20), on a payload shaped like the real one. */
class KiaVehicleSummaryParseTest {
    private fun payload(vararg extra: Pair<String, String>): JsonObject {
        val base = mapOf(
            "vehicleIdentifier" to "\"VIN00000000000001\"",
            "nickName" to "\"EV6\"",
            "modelName" to "\"EV6\"",
            "vehicleKey" to "\"key-1\"",
            "fuelType" to "4",
            "mileage" to "\"12345\"",
        ) + extra.toMap().mapValues { "\"${it.value}\"" }
        val body = base.entries.joinToString(",") { "\"${it.key}\":${it.value}" }
        return Json.parseToJsonElement("{$body}") as JsonObject
    }

    @Test
    fun headUnitDescriptorsAndYearAreCaptured() {
        val s = parseKiaVehicleSummary(
            payload(
                "genType" to "W",
                "generation" to "Gen5W",
                "headUnitType" to "STD5W",
                "headUnitName" to "AVN",
                "modelYear" to "2023",
            ),
        )!!
        assertEquals("W", s.genType)
        assertEquals("Gen5W", s.generation)
        assertEquals("STD5W", s.headUnitType)
        assertEquals("AVN", s.headUnitName)
        assertEquals(2023, s.year)
        assertEquals("12345", s.odometer)
    }

    @Test
    fun missingDescriptorsStayNullAndIdIsRequired() {
        val bare = parseKiaVehicleSummary(payload())!!
        assertNull(bare.genType)
        assertNull(bare.generation)
        assertNull(bare.year)
        assertNull(parseKiaVehicleSummary(JsonObject(emptyMap())))
    }
}

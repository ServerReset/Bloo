package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ReportedFactsTest {
    @Test fun flattensReadablyAndLeavesOutPrivateAndTimes() {
        val obj = Json.parseToJsonElement(
            """{"evStatus":{"batteryStatus":81,"batteryCharge":false},"vehicleLocation":{"coord":{"lat":43.6,"lon":-79.3}},
               "vin":"X","dateTime":"2026-12-04T10:00:00Z","tirePressure":{"frontLeft":"36"},"nickName":"My car"}""",
        ).jsonObject
        val facts = ReportedFacts.flatten(obj)
        assertEquals("81", facts["Ev status › Battery status"])
        assertEquals("No", facts["Ev status › Battery charge"])
        assertEquals("36", facts["Tire pressure › Front left"])
        assertFalse(facts.keys.any { it.contains("Lat") || it.contains("Vin") || it.contains("Nick") || it.contains("Date time") })
    }
}

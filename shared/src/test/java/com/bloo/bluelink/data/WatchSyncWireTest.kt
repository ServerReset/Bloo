package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Pins the phone-watch wire format: the two devices update separately, so an old watch must read a
 * new phone's payload and a new watch must read an old one. A rename or a dropped default here
 * breaks the pair silently in the field, so the exact key names live in a literal.
 */
class WatchSyncWireTest {
    @Test fun `an all-default payload is an empty object and decodes back`() {
        assertEquals("{}", BlooJson.encodeToString(WatchSyncPayload.serializer(), WatchSyncPayload()))
        assertEquals(WatchSyncPayload(), BlooJson.decodeFromString(WatchSyncPayload.serializer(), "{}"))
    }

    @Test fun `the current keys decode by name`() {
        val json = """
            {"selectedVin":"VIN1","sentAtMs":123,"fahrenheit":false,
             "glass":{"clarity":0.5,"ultra":true},"advancedLogging":true}
        """.trimIndent()
        val p = BlooJson.decodeFromString(WatchSyncPayload.serializer(), json)
        assertEquals("VIN1", p.selectedVin)
        assertEquals(123L, p.sentAtMs)
        assertEquals(false, p.fahrenheit)
        assertEquals(WatchGlass(clarity = 0.5f, ultra = true), p.glass)
        assertEquals(true, p.advancedLogging)
    }

    @Test fun `a newer phone's unknown keys are ignored, not fatal`() {
        val p = BlooJson.decodeFromString(
            WatchSyncPayload.serializer(),
            """{"selectedVin":"VIN1","somethingFromAFutureBuild":{"x":1}}""",
        )
        assertEquals("VIN1", p.selectedVin)
    }

    @Test fun `an older phone's missing keys fall back to defaults`() {
        val p = BlooJson.decodeFromString(WatchSyncPayload.serializer(), """{"selectedVin":"VIN1"}""")
        assertNull(p.glass)
        assertEquals(true, p.fahrenheit)
        assertEquals(false, p.advancedLogging)
    }
}

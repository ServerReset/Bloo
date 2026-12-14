package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Parsing a brand API's body: valid JSON comes back, anything else becomes the app's one exception. */
class ApiParsingTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun `a valid body parses`() {
        val el = parseJsonOrThrow(json, """{"a": 1}""", code = 200, message = "ok")
        assertEquals(1, el.jsonObject["a"]?.jsonPrimitive?.int)
    }

    @Test fun `a non-JSON body becomes a BlueLinkException with the code`() {
        val e = assertFailsWith<BlueLinkException> {
            parseJsonOrThrow(json, "<html>blocked by a firewall</html>", code = 403, message = "blocked")
        }
        assertEquals(403, e.code)
        assertEquals("blocked", e.message)
    }

    @Test fun `a truncated body is the same exception, not a crash`() {
        assertFailsWith<BlueLinkException> { parseJsonOrThrow(json, """{"a": """, code = 502, message = "gateway") }
    }

    @Test fun `a failure message comes from the brand's own field when it has one`() {
        val msg = friendlyFailure(json, """{"error": {"message": "Vehicle is offline"}}""", brand = "Bloo", code = 500) {
            it["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
        }
        assertEquals("Vehicle is offline", msg)
    }

    @Test fun `a failure message falls back when the field is missing`() {
        val pick = { obj: kotlinx.serialization.json.JsonObject ->
            obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
        }
        assertEquals("Bloo request failed (HTTP 500)", friendlyFailure(json, """{"other": 1}""", "Bloo", 500, pick))
        assertEquals("Bloo request failed (HTTP 500)", friendlyFailure(json, "not json", "Bloo", 500, pick))
        assertEquals("Bloo request failed (HTTP 500)", friendlyFailure(json, """{"error": {"message": ""}}""", "Bloo", 500, pick))
    }
}

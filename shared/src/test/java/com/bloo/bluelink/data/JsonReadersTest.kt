package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The JSON readers every vehicle API shares, pinned at their edges: the parsers above them are
 * tested end to end, but these loose-reading quirks (the literal "null" string, a decimal read as
 * an int, a 0/1 flag, array indexing by path key) are semantics parsers silently rely on.
 */
class JsonReadersTest {

    private fun json(text: String): JsonElement = Json.parseToJsonElement(text)

    // ---- str ----

    @Test fun str_readsStringsButNotTheLiteralNull() {
        assertEquals("hello", json("\"hello\"").str())
        // Some services send the word null as a string; it means absent.
        assertNull(json("\"null\"").str())
        // The readers are loose all through: a number primitive reads as its text.
        assertEquals("5", json("5").str())
        assertNull(json("{\"a\":1}").str())
        assertNull((null as JsonElement?).str())
    }

    // ---- int / dbl / bool ----

    @Test fun numericReadersReadNumbersAndTheirStringForms() {
        assertEquals(5, json("5").int())
        assertEquals(5, json("\"5\"").int())
        assertNull(json("5.7").int())
        assertEquals(5.7, json("5.7").dbl())
        assertEquals(5.7, json("\"5.7\"").dbl())
        assertNull(json("true").dbl())
    }

    @Test fun boolReadsBooleans() {
        assertEquals(true, json("true").bool())
        assertEquals(false, json("false").bool())
        assertNull(json("1").bool())
        assertNull(json("\"yes\"").bool())
    }

    // ---- intLoose ----

    @Test fun intLooseAcceptsDecimalsByTruncating() {
        assertEquals(5, json("5").intLoose())
        assertEquals(5, json("5.9").intLoose())
        assertEquals(-5, json("-5.9").intLoose())
        assertEquals(5, json("\"5.9\"").intLoose())
        assertNull(json("\"x\"").intLoose())
        assertNull((null as JsonElement?).intLoose())
    }

    // ---- flag ----

    @Test fun flagToleratesBooleansAndZeroOne() {
        assertEquals(true, json("true").flag())
        assertEquals(false, json("false").flag())
        assertEquals(true, json("1").flag())
        assertEquals(false, json("0").flag())
        assertEquals(true, json("2").flag())
        assertNull(json("\"yes\"").flag())
        assertNull((null as JsonElement?).flag())
    }

    // ---- obj ----

    @Test fun objOnlyReadsObjects() {
        assertEquals(1, json("{\"a\":1}").obj()?.size)
        assertNull(json("[1,2]").obj())
        assertNull((null as JsonElement?).obj())
    }

    // ---- path ----

    @Test fun pathDescendsObjectsAndArrays() {
        val root = json("{\"a\":{\"b\":[10,20,30]}}")
        assertEquals("20", root.path("a", "b", "1")?.toString())
        assertEquals("10", root.path("a", "b", "0")?.toString())
    }

    @Test fun pathMissesHonestly() {
        val root = json("{\"a\":{\"b\":[10,20,30]}}")
        assertNull(root.path("a", "b", "3")) // past the array end
        assertNull(root.path("a", "b", "x")) // a non-numeric key cannot index an array
        assertNull(root.path("a", "missing", "deeper")) // gone mid-path
        assertNull(root.path("a", "b", "0", "deeper")) // cannot descend into a number
        assertNull((null as JsonElement?).path("a"))
    }

    // ---- kmToMi ----

    @Test fun kmToMiDividesByTheOneExactFactor() {
        assertEquals(1.0, 1.609344.kmToMi())
        assertEquals(0.0, 0.0.kmToMi())
        // Round trip is exact by construction (the same constant both ways).
        assertEquals(100.0, 100.0.kmToMi() * KM_PER_MI, 1e-9)
    }
}

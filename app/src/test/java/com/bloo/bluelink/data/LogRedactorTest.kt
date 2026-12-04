package com.bloo.bluelink.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogRedactorTest {
    @Test fun masksVinEmailPlaceAndTokens() {
        val vin = "KM8KRDAF1PU123456"
        val raw = "Locked $vin for someone@example.com at 43.64260, -79.38710 lat=43.6 Bearer abc.def eyJhbGciOi.eyJzdWIi.sig"
        val out = LogRedactor.redact(raw)
        assertFalse(out.contains(vin))
        assertFalse(out.contains("someone@example.com"))
        assertFalse(out.contains("43.64260"))
        assertFalse(out.contains("eyJhbGciOi"))
        assertTrue(out.contains("<VIN>"))
        assertTrue(out.contains("<email>"))
        assertTrue(out.contains("<location>"))
        assertTrue(out.contains("lat=<hidden>"))
        assertTrue(out.contains("Bearer <token>"))
    }

    @Test fun replacesKnownCarNamesWithNumberedLabels() {
        val out = LogRedactor.redact("Weekend Car unlocked, My Weekend Car Plus locked", mapOf("Weekend Car" to "<car 1>", "My Weekend Car Plus" to "<car 2>"))
        assertEquals("<car 1> unlocked, <car 2> locked", out)
    }

    @Test fun leavesOrdinaryLinesAlone() {
        val line = "frame 1: 83.3ms, build 4656, p50 15 p95 21"
        assertEquals(line, LogRedactor.redact(line))
    }
}

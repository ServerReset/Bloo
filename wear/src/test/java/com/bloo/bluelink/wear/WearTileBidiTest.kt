package com.bloo.bluelink.wear

import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.wear.glanceDetail
import com.bloo.bluelink.wear.glanceValue
import com.bloo.bluelink.wear.ltrReading
import kotlin.test.Test
import kotlin.test.assertEquals

/** A numeric reading keeps its order in RTL; Arabic words are left alone; the formatters stay plain. */
class WearTileBidiTest {
    private val car = VehicleSnapshot(vin = "V", name = "My Car", model = "M", isEv = true, percent = 72, rangeMi = 214, locked = true)

    @Test
    fun numericReadingsAreIsolated() {
        assertEquals("\u206672%\u2069", ltrReading("72%"))
        assertEquals("\u2066181 mi\u2069", ltrReading("181 mi"))
    }

    @Test
    fun wordsWithoutDigitsAreNot() {
        assertEquals("مقفل", ltrReading("مقفل"))
        assertEquals("Parked", ltrReading("Parked"))
    }

    @Test
    fun theFormattersStayPlainText() {
        // The isolate is applied where the tile draws, so these stay assertable as text.
        assertEquals("72%", glanceValue(car, metric = false))
        assertEquals("مقفل · 214 mi", glanceDetail("72%", "مقفل", "214 mi"))
    }
}

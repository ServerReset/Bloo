package com.bloo.bluelink.data

import java.util.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

/** Small shared formatters: clock text, temperature conversion, service odometer, and the API's GMT offset header. */
class FormatHelpersTest {
    @Test fun `a minute of the day reads as zero-padded HH mm`() {
        assertEquals("00:00", formatMinuteOfDay(0))
        assertEquals("01:30", formatMinuteOfDay(90))
        assertEquals("12:00", formatMinuteOfDay(12 * 60))
        assertEquals("23:59", formatMinuteOfDay(23 * 60 + 59))
    }

    @Test fun `celsius to fahrenheit at the anchors`() {
        assertEquals(32.0, cToF(0.0), 1e-9)
        assertEquals(212.0, cToF(100.0), 1e-9)
        assertEquals(-40.0, cToF(-40.0), 1e-9)
        assertEquals(98.6, cToF(37.0), 1e-9)
    }

    @Test fun `the next service is one interval past the last`() {
        assertEquals(12_500, nextServiceMiles(10_000, 2_500))
        assertEquals(10_000, nextServiceMiles(10_000, 0))
    }

    @Test fun `trip distance reads in the preferred unit, one decimal`() {
        val original = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.US)
            assertEquals("10.0 mi", formatTripDistance(10.0, metric = false))
            assertEquals("16.1 km", formatTripDistance(10.0, metric = true))
        } finally {
            java.util.Locale.setDefault(original)
        }
    }

    @Test fun `a download label is the verb and whole percent`() {
        assertEquals("Downloading… 0%", downloadLabel(0f))
        assertEquals("Downloading… 42%", downloadLabel(0.42f))
        assertEquals("Downloading… 100%", downloadLabel(1f))
        assertEquals("Preparing… 50%", downloadLabel(0.5f, verb = "Preparing…"))
    }

    @Test fun `miles until service are signed and null when unknown`() {
        assertEquals(2_500, serviceDue(odometerMiles = 10_000, lastServiceMiles = 10_000, intervalMiles = 2_500))
        assertEquals(-300, serviceDue(odometerMiles = 12_800, lastServiceMiles = 10_000, intervalMiles = 2_500))
        assertEquals(0, serviceDue(odometerMiles = 12_500, lastServiceMiles = 10_000, intervalMiles = 2_500))
        assertEquals(null, serviceDue(odometerMiles = null, lastServiceMiles = 10_000, intervalMiles = 2_500))
        assertEquals(null, serviceDue(odometerMiles = 10_000, lastServiceMiles = null, intervalMiles = 2_500))
        assertEquals(null, serviceDue(odometerMiles = 10_000, lastServiceMiles = 10_000, intervalMiles = null))
    }

    @Test fun `the service countdown says due or overdue with the distance in words`() {
        val grouped = { mi: Int -> "$mi mi" }
        assertEquals("Due in 2500 mi", serviceCountdown(2_500, grouped))
        assertEquals("Due in 0 mi", serviceCountdown(0, grouped))
        assertEquals("Overdue by 300 mi", serviceCountdown(-300, grouped))
    }

    @Test fun `the GMT offset header is whole hours, sign kept`() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("GMT+02:00"))
            assertEquals("2", gmtOffsetHours())
            TimeZone.setDefault(TimeZone.getTimeZone("GMT-05:00"))
            assertEquals("-5", gmtOffsetHours())
            TimeZone.setDefault(TimeZone.getTimeZone("GMT"))
            assertEquals("0", gmtOffsetHours())
        } finally {
            TimeZone.setDefault(original)
        }
    }
}

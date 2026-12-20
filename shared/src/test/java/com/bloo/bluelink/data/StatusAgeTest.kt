package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/** The report-time parse and the keep-the-newer rule behind GitHub issue #13 (stale data on opening the app). */
class StatusAgeTest {

    private val nov29noon = 1_795_953_600_000L // 2026-11-29T12:00:00Z

    @Test
    fun `every backend's report time reads as the same instant`() {
        assertEquals(nov29noon, parseReportTime("2026-11-29T12:00:00Z")) // US Hyundai / Genesis
        assertEquals(nov29noon, parseReportTime("2026-11-29T13:00:00+01:00"))
        assertEquals(nov29noon, parseReportTime("20261129120000")) // Canada, Kia US
        assertEquals(nov29noon, parseReportTime("20261129120000.000")) // Europe
        assertEquals(nov29noon, parseReportTime("2026-11-29T12:00:00")) // no offset: read as UTC
        assertEquals(nov29noon, parseReportTime("  20261129120000  ")) // stray whitespace is trimmed
        assertNull(parseReportTime(null))
        assertNull(parseReportTime(""))
        assertNull(parseReportTime("yesterday"))
        assertNull(parseReportTime("2026112912000")) // 13 digits: too short for the compact form
        assertNull(parseReportTime("20261345999999")) // 14 digits, but no such month/day
    }

    private fun status(at: String?) = VehicleStatus(dateTime = at)

    @Test
    fun `an older server snapshot does not replace a newer reading`() {
        val held = status("20261129120000")
        val older = status("20261121080000") // eight days earlier
        assertSame(held, newerStatus(held, older, refresh = false))
    }

    @Test
    fun `a newer or equal reading replaces the held one`() {
        val held = status("20261121080000")
        val newer = status("20261129120000")
        assertSame(newer, newerStatus(held, newer, refresh = false))
        val same = status("20261121080000")
        assertSame(same, newerStatus(held, same, refresh = false))
    }

    @Test
    fun `a refresh, a first reading or an unreadable time always takes the incoming reading`() {
        val held = status("20261129120000")
        val older = status("20261121080000")
        assertSame(older, newerStatus(held, older, refresh = true))
        assertSame(older, newerStatus(null, older, refresh = false))
        val unknown = status(null)
        assertSame(unknown, newerStatus(held, unknown, refresh = false))
        // And when it is the held reading whose time cannot be read, the incoming one wins too.
        assertSame(older, newerStatus(unknown, older, refresh = false))
    }
}

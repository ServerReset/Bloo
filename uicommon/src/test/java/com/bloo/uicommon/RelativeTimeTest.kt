package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals

/** The tick cadence of a relative label: as often as the label can change, never more. */
class RelativeTimeTest {
    @Test fun `under a minute ticks every ten seconds`() {
        assertEquals(10_000L, relativeTickMs(0))
        assertEquals(10_000L, relativeTickMs(59_999))
    }

    @Test fun `under an hour ticks every minute`() {
        assertEquals(60_000L, relativeTickMs(60_000))
        assertEquals(60_000L, relativeTickMs(3_599_999))
    }

    @Test fun `older ticks every fifteen minutes`() {
        assertEquals(900_000L, relativeTickMs(3_600_000))
        assertEquals(900_000L, relativeTickMs(86_400_000))
    }

    @Test fun `a clock that runs behind still ticks fastest`() {
        // A reading from the future (clock skew) is treated as the freshest case, not a negative delay.
        assertEquals(10_000L, relativeTickMs(-5_000))
    }
}

package com.bloo.bluelink.wear

import kotlin.test.Test
import kotlin.test.assertEquals

/** The line under the tile's value: the car's state and next number, never the value again. */
class BlooGlanceDetailTest {
    @Test fun `a no-battery car does not say Locked twice`() {
        // The value is the lock state when there is no charge to show, so the line drops it.
        assertEquals("Parked", glanceDetail("Locked", "Parked", "Locked"))
    }

    @Test fun `an EV keeps its state and next number`() {
        assertEquals("Parked · 181 mi", glanceDetail("72%", "Parked", "181 mi"))
        assertEquals("Charging · 45 min left", glanceDetail("72%", "Charging", "45 min left"))
    }

    @Test fun `the same word twice is said once`() {
        assertEquals("Parked", glanceDetail("72%", "Parked", "Parked"))
    }

    @Test fun `nothing to say is an empty line`() {
        assertEquals("", glanceDetail("Locked", null, null))
    }
}

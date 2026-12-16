package com.bloo.bluelink.wear

import com.bloo.bluelink.data.VehicleSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The main tile's glance, decided before anything is drawn: the combinations the layout used to hide. */
class BlooGlanceTest {
    private fun car(
        percent: Int? = null, rangeMi: Int? = null, locked: Boolean? = null,
        charging: Boolean? = null, chargeMinutes: Int? = null, limit: Int? = null,
        fetchedAt: Long = System.currentTimeMillis(),
    ) = VehicleSnapshot(
        vin = "V", name = "Car", model = "M", isEv = true,
        percent = percent, rangeMi = rangeMi, locked = locked, charging = charging,
        chargeMinutes = chargeMinutes, chargeLimitPct = limit, fetchedAt = fetchedAt,
    )

    @Test fun `an old charging reading says it is old, not what it was doing`() {
        val now = System.currentTimeMillis()
        val g = glanceOf(car(percent = 72, charging = true, chargeMinutes = 45, fetchedAt = now - 2 * 3_600_000L), metric = false, now = now)
        assertEquals("72%", g.value)
        assertTrue(g.stale)
        // The stale age replaces "Charging · 45 min left": a timed session may long be over.
        assertEquals("2 hr ago", g.detail)
        // The charge itself is still drawn.
        assertNotNull(g.ring)
    }

    @Test fun `a fresh charging car says how long is left`() {
        val g = glanceOf(car(percent = 72, charging = true, chargeMinutes = 45), metric = false)
        assertFalse(g.stale)
        assertEquals("Charging · 45 min left", g.detail)
    }

    @Test fun `a car with no battery has no ring`() {
        val g = glanceOf(
            VehicleSnapshot(vin = "V", name = "Car", model = "M", isEv = false, locked = true, engineOn = false),
            metric = false,
        )
        assertNull(g.ring)
        assertEquals("", g.ringDescription)
        assertEquals("Locked", g.value)
        // The value already says Locked, so the line does not repeat it.
        assertEquals("Parked", g.detail)
    }

    @Test fun `the ring's fill and words follow the limit`() {
        val g = glanceOf(car(percent = 72, limit = 80), metric = false)
        assertEquals(0.9f, g.ring!!, 0.001f)
        assertEquals("Charge 72 percent, 80 percent limit", g.ringDescription)
    }
}

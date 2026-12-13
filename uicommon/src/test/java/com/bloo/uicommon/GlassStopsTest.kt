package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertNotEquals

/** Old stored transparencies map onto the named stops: exact values, between them, past them, and never Ultra. */
class GlassStopsTest {
    @Test fun `each stored stop value maps to its own index`() {
        GlassStops.forEachIndexed { i, stop ->
            if (!stop.ultra) assertEquals(i, nearestGlassStop(stop.transparency))
        }
    }

    @Test fun `values between stops pick the closest`() {
        assertEquals(0, nearestGlassStop(0.4f))
        assertEquals(1, nearestGlassStop(0.6f))
        assertEquals(2, nearestGlassStop(0.78f))
        assertEquals(3, nearestGlassStop(0.88f))
    }

    @Test fun `values past the ends clamp to the first and last stop`() {
        assertEquals(0, nearestGlassStop(-1f))
        assertEquals(4, nearestGlassStop(2f))
    }

    @Test fun `ultra is never chosen -- it is a separate switch`() {
        assertNotEquals(GlassStops.indexOfFirst { it.ultra }, nearestGlassStop(1f))
        assertEquals(4, nearestGlassStop(1f))
    }

    @Test fun `an old free value still lands on a real stop`() {
        assertEquals(1, nearestGlassStop(0.62f))
    }

    @Test fun `the stops run frosted to crystal, then ultra`() {
        assertEquals(listOf("Frosted", "Medium", "Soft clear", "Clear", "Crystal", "Ultra"), GlassStops.map { it.name })
        assertTrue(GlassStops.last().ultra)
        assertEquals(1, GlassStops.count { it.ultra })
    }

    @Test fun `a legacy solid zero lands on the most frosted stop`() {
        // The old Solid (0%) stop is gone.
        assertEquals(0, nearestGlassStop(0f))
    }
}

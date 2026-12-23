package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A reset restores what ships, not a stale tuning value. */
class PerfOverridesTest {
    @Test
    fun resetRestoresTheShippedDefaults() {
        PerfOverrides.noBlur = true
        PerfOverrides.pagerBeyond = 0
        PerfOverrides.eagerPebbles = 3
        PerfOverrides.pageTurnFx = false
        PerfOverrides.reset()
        assertFalse(PerfOverrides.noBlur)
        assertEquals(1, PerfOverrides.pagerBeyond, "the preload the A/B settled on")
        assertEquals(1, PerfOverrides.eagerPebbles)
        assertTrue(PerfOverrides.pageTurnFx)
    }
}

package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Small scale math: how layout spacing follows a size scale, the cascade overshoot easing, and the segment stretch. */
class ScaleMathTest {
    @Test fun `spacing follows a size scale at half strength`() {
        assertEquals(1f, spaceScaleFor(1f), 0.001f)
        assertEquals(1.5f, spaceScaleFor(2f), 0.001f)
        assertEquals(0.75f, spaceScaleFor(0.5f), 0.001f)
    }

    @Test fun `a shrunken scale stays closer to one than the scale itself`() {
        assertTrue(spaceScaleFor(0.5f) > 0.5f)
        assertTrue(spaceScaleFor(0.5f) < 1f)
    }

    @Test fun `the cascade easing starts at zero and lands at one`() {
        assertEquals(0f, cascadeOvershoot(0f), 0.001f)
        assertEquals(1f, cascadeOvershoot(1f), 0.001f)
    }

    @Test fun `the cascade overshoots past one before landing`() {
        val peak = (1..99).maxOf { cascadeOvershoot(it / 100f) }
        assertTrue(peak > 1f, "peak $peak")
    }

    @Test fun `the cascade never dips below zero`() {
        // The polynomial is 0 at t=0 up to float noise (-6e-8), so compare with a small epsilon.
        for (i in 0..100) assertTrue(cascadeOvershoot(i / 100f) >= -1e-5f, "at ${i / 100f}")
    }

    @Test fun `the chosen segment stretches more when there are fewer options`() {
        assertEquals(2.2f, stretchRatio(1))
        assertEquals(2.2f, stretchRatio(2))
        assertEquals(1.9f, stretchRatio(3))
        assertEquals(1.6f, stretchRatio(4))
        assertEquals(1.4f, stretchRatio(5))
        assertTrue(stretchRatio(5) < stretchRatio(4))
    }

    @Test fun `the pebble row keeps following the cascade curve`() {
        for (t in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            assertEquals(cascadeOvershoot(t), pebbleRowOvershoot(t), 1e-6f, "at $t")
        }
    }
}

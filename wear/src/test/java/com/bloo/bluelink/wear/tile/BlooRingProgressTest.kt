package com.bloo.bluelink.wear

import kotlin.test.Test
import kotlin.test.assertEquals

/** The edge ring's scale: toward the charge limit when there is one, else toward 100%. */
class BlooRingProgressTest {
    @Test fun `no reading fills nothing`() {
        assertEquals(0f, ringProgress(null, 80), 0.001f)
    }

    @Test fun `without a limit the ring is the charge itself`() {
        assertEquals(0.72f, ringProgress(72, null), 0.001f)
    }

    @Test fun `a limit is the ring's full scale`() {
        // 72 of an 80% limit is 90% of the ring, and at the limit it is full.
        assertEquals(0.9f, ringProgress(72, 80), 0.001f)
        assertEquals(1f, ringProgress(80, 80), 0.001f)
    }

    @Test fun `past the limit overflows instead of clipping`() {
        // The M3 indicator draws progress above 1 in its overflow colour: a limit lowered under the charge shows.
        assertEquals(1.0625f, ringProgress(85, 80), 0.001f)
    }

    @Test fun `a nonsense limit is ignored`() {
        assertEquals(0.72f, ringProgress(72, 0), 0.001f)
        assertEquals(0.72f, ringProgress(72, 150), 0.001f)
    }
}

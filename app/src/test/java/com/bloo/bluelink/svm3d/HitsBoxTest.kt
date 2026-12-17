package com.bloo.bluelink.svm3d

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The ray/box test the surround builder uses to tell whether a ray hits the car's own body. */
class HitsBoxTest {
    private val lo = doubleArrayOf(0.0, 0.0, 0.0)
    private val hi = doubleArrayOf(1.0, 1.0, 1.0)

    private fun hits(o: DoubleArray, d: DoubleArray) = SurroundBuilder.hitsBox(o, d, lo, hi)

    @Test fun `a ray through the box hits`() {
        assertTrue(hits(doubleArrayOf(0.5, 0.5, -1.0), doubleArrayOf(0.0, 0.0, 1.0)))
    }

    @Test fun `a ray pointing away from the box misses`() {
        assertFalse(hits(doubleArrayOf(0.5, 0.5, 2.0), doubleArrayOf(0.0, 0.0, 1.0)))
        assertFalse(hits(doubleArrayOf(2.0, 0.5, 0.5), doubleArrayOf(1.0, 0.0, 0.0)))
    }

    @Test fun `a ray starting inside hits`() {
        assertTrue(hits(doubleArrayOf(0.5, 0.5, 0.5), doubleArrayOf(0.0, 0.0, 1.0)))
    }

    @Test fun `a parallel ray is decided by whether it lies inside the other slabs`() {
        assertTrue(hits(doubleArrayOf(0.5, 0.5, 0.5), doubleArrayOf(1.0, 0.0, 0.0)), "parallel and inside")
        assertFalse(hits(doubleArrayOf(0.5, 1.5, 0.5), doubleArrayOf(1.0, 0.0, 0.0)), "parallel but outside")
    }

    @Test fun `a ray that only grazes a corner still counts`() {
        // At t = 2 it passes exactly through (0, 0, 0), a corner of the box.
        assertTrue(hits(doubleArrayOf(2.0, 2.0, -2.0), doubleArrayOf(-1.0, -1.0, 1.0)))
    }
}

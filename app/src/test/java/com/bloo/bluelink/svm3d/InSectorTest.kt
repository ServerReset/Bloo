package com.bloo.bluelink.svm3d

import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which camera's 90-degree sector a ground point falls in (front 0, right 90, rear 180, left -90). */
class InSectorTest {
    /** The point at azimuth [deg] (0 = straight ahead, 90 = right), as x/y. */
    private fun az(deg: Double): Pair<Double, Double> {
        val r = Math.toRadians(deg)
        return sin(r) to cos(r)
    }

    private fun inside(cam: String, deg: Double, margin: Double = 0.0): Boolean {
        val (x, y) = az(deg)
        return SurroundBuilder.inSector(cam, x, y, margin)
    }

    @Test fun `an unlisted camera owns no sector instead of crashing`() {
        assertFalse(inside("sideways", 0.0))
        assertFalse(inside("", 90.0))
    }

    @Test fun `each camera owns its own quarter`() {
        assertTrue(inside("front", 0.0))
        assertTrue(inside("right", 90.0))
        assertTrue(inside("rear", 180.0))
        assertTrue(inside("left", -90.0))
    }

    @Test fun `a neighbouring quarter is outside`() {
        assertFalse(inside("front", 90.0))
        assertFalse(inside("front", -90.0))
        assertFalse(inside("right", 0.0))
        assertFalse(inside("rear", 0.0))
    }

    @Test fun `the edge is exactly 45 degrees, and the margin widens it`() {
        assertTrue(inside("front", 44.0))
        assertFalse(inside("front", 45.0), "the comparison is strict")
        assertTrue(inside("front", 45.0, margin = 1.0))
    }

    @Test fun `the sector wraps around zero`() {
        assertTrue(inside("front", -1.0))
        assertTrue(inside("front", 359.0))
        assertTrue(inside("rear", -179.0))
    }
}

package com.bloo.bluelink.svm3d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The fisheye projection of the surround view's cameras: what a point in the car frame becomes. */
class SvmCameraProjectTest {
    private val cam = SvmCalibration.FRONT

    private fun project(x: Double, y: Double, z: Double): Pair<DoubleArray, Boolean> {
        val out = DoubleArray(2)
        val ok = cam.project(x, y, z, out)
        return out to ok
    }

    /** The camera's optical axis in the car frame: the forward column of its rotation. */
    private val forward get() = doubleArrayOf(cam.r[2], cam.r[5], cam.r[8])

    @Test fun `a point on the optical axis is the principal point`() {
        val d = 5.0
        val f = forward
        val (out, ok) = project(cam.x + d * f[0], cam.y + d * f[1], cam.z + d * f[2])
        assertTrue(ok)
        assertEquals(cam.cx, out[0], 1e-6)
        assertEquals(cam.cy, out[1], 1e-6)
    }

    @Test fun `a point behind the camera is refused`() {
        val d = 5.0
        val f = forward
        // Past 100 degrees off the axis the lens has nothing useful, and directly behind is 180.
        val (_, ok) = project(cam.x - d * f[0], cam.y - d * f[1], cam.z - d * f[2])
        assertFalse(ok)
    }

    @Test fun `a point to the right lands right of one to the left`() {
        val (right, okRight) = project(cam.x + 1.0, 5.0, 0.0)
        val (left, okLeft) = project(cam.x - 1.0, 5.0, 0.0)
        assertTrue(okRight)
        assertTrue(okLeft)
        assertTrue(right[0] > left[0], "u: right=${right[0]} left=${left[0]}")
    }
}

package com.bloo.bluelink.svm3d

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals

/** The camera frame the surround view is built on: an orthonormal, right-handed frame pointing where yaw/pitch say. */
class SvmCameraTest {
    private val yaw = 0.3
    private val pitch = -0.2
    private val r = SvmCamera.rotation(yaw, pitch, roll = 0.1)

    /** The matrix is row-major with the axes as columns: right, down, forward. */
    private fun col(c: Int) = doubleArrayOf(r[c], r[3 + c], r[6 + c])
    private fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
    private fun norm(a: DoubleArray) = sqrt(dot(a, a))
    private fun cross(a: DoubleArray, b: DoubleArray) = doubleArrayOf(
        a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0],
    )

    @Test fun `the frame is orthonormal`() {
        val right = col(0); val down = col(1); val forward = col(2)
        assertEquals(1.0, norm(right), 1e-9, "right")
        assertEquals(1.0, norm(down), 1e-9, "down")
        assertEquals(1.0, norm(forward), 1e-9, "forward")
        assertEquals(0.0, dot(right, down), 1e-9)
        assertEquals(0.0, dot(right, forward), 1e-9)
        assertEquals(0.0, dot(down, forward), 1e-9)
    }

    @Test fun `forward is the yaw and pitch direction, and the frame is right-handed`() {
        val forward = col(2)
        assertEquals(sin(yaw) * cos(pitch), forward[0], 1e-9)
        assertEquals(cos(yaw) * cos(pitch), forward[1], 1e-9)
        assertEquals(sin(pitch), forward[2], 1e-9)
        // right x down = forward, so the projection's sign conventions hold.
        val c = cross(col(0), col(1))
        assertEquals(forward[0], c[0], 1e-9)
        assertEquals(forward[1], c[1], 1e-9)
        assertEquals(forward[2], c[2], 1e-9)
    }
}

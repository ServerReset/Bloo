package com.bloo.bluelink.svm3d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The fade at the edge of the floor the 3D view draws: full inside the reach, gone past it, linear between. */
class EdgeFadeTest {
    @Test fun `inside the reach is fully shown and past it fully gone`() {
        assertEquals(1.0, SurroundFloor.edgeFade(0.0), 1e-9)
        assertEquals(1.0, SurroundFloor.edgeFade(Backdrop.FLOOR_REACH + 0.15), 1e-9)
        assertEquals(0.0, SurroundFloor.edgeFade(Backdrop.FLOOR_REACH + 0.3), 1e-9)
        assertEquals(0.0, SurroundFloor.edgeFade(1e6), 1e-9)
    }

    @Test fun `the feather is linear over its last 15 centimetres`() {
        assertEquals(0.5, SurroundFloor.edgeFade(Backdrop.FLOOR_REACH + 0.225), 1e-6)
    }

    @Test fun `it never rises with distance`() {
        var last = 2.0
        var r = 0.0
        while (r <= Backdrop.FLOOR_REACH + 0.4) {
            val f = SurroundFloor.edgeFade(r)
            assertTrue(f <= last + 1e-9, "rose at r=$r: $last -> $f")
            last = f
            r += 0.01
        }
    }
}

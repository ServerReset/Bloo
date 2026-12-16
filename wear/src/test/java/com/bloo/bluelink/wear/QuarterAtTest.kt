package com.bloo.bluelink.wear

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import kotlin.test.Test
import kotlin.test.assertEquals

/** The face's touch map: the hub, the gap around it, the four quarters, and nothing on the ring. */
class QuarterAtTest {
    private val size = IntSize(384, 384) // 192dp at 2x, with pxU = 1 for the face's dp measures
    private fun at(x: Float, y: Float) = quarterAt(Offset(x, y), size, pxU = 1f)

    @Test fun `the middle is the hub`() {
        assertEquals(QuadrantPress.HUB, at(192f, 192f))
    }

    @Test fun `the gap between the hub and the quarters belongs to neither`() {
        // Hub radius 38, inner gap 4: 40 is past the hub and inside the gap.
        assertEquals(QuadrantPress.NONE, at(192f, 152f))
    }

    @Test fun `each quarter is found by its sign`() {
        assertEquals(0, at(100f, 100f), "top left")
        assertEquals(1, at(300f, 100f), "top right")
        assertEquals(2, at(100f, 300f), "bottom left")
        assertEquals(3, at(300f, 300f), "bottom right")
    }

    @Test fun `past the quarters is the ring, not a quarter`() {
        // The quarters end 13dp in from the edge (outer = 192 - 13).
        assertEquals(QuadrantPress.NONE, at(192f, 12f))
        assertEquals(QuadrantPress.NONE, at(12f, 192f))
    }

    @Test fun `a face with no size has no target`() {
        assertEquals(QuadrantPress.NONE, quarterAt(Offset(0f, 0f), IntSize(0, 0), pxU = 1f))
    }
}

package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Keeping a car's marker inside the map window: inside is untouched, outside pins to the edge. */
class EdgePinTest {
    @Test fun `a window with no size leaves the car where it is`() {
        assertEquals(EdgePin(100f, 200f, 1f), edgePin(100f, 200f, halfW = 0f, halfTop = 50f, halfBottom = 50f))
        assertEquals(EdgePin(100f, 200f, 1f), edgePin(100f, 200f, halfW = 10f, halfTop = 0f, halfBottom = 50f))
    }

    @Test fun `a car inside the window is untouched`() {
        assertEquals(EdgePin(30f, -20f, 1f), edgePin(30f, -20f, halfW = 100f, halfTop = 50f, halfBottom = 80f))
    }

    @Test fun `a car exactly on the edge counts as inside`() {
        assertEquals(1f, edgePin(100f, 0f, halfW = 100f, halfTop = 50f, halfBottom = 80f).scale)
    }

    @Test fun `a car past the right edge pins to it and keeps its direction`() {
        val pin = edgePin(400f, 100f, halfW = 100f, halfTop = 50f, halfBottom = 200f)
        assertEquals(EdgePinScale, pin.scale)
        assertEquals(100f, pin.x, 0.01f)
        assertEquals(25f, pin.y, 0.01f) // same slope: 100 * (100/400)
    }

    @Test fun `the window is taller below than above`() {
        val up = edgePin(0f, -1000f, halfW = 100f, halfTop = 50f, halfBottom = 200f)
        val down = edgePin(0f, 1000f, halfW = 100f, halfTop = 50f, halfBottom = 200f)
        assertEquals(-50f, up.y, 0.01f)
        assertEquals(200f, down.y, 0.01f)
    }

    @Test fun `a pinned car never leaves the window`() {
        val pin = edgePin(-300f, 500f, halfW = 100f, halfTop = 50f, halfBottom = 200f)
        assertTrue(pin.x in -100f..100f, "x ${pin.x}")
        assertTrue(pin.y in -50f..200f, "y ${pin.y}")
        assertEquals(EdgePinScale, pin.scale)
    }

    @Test fun `a diagonal car is pinned where its line meets the window`() {
        // (300, 400) is below the middle, so the bottom inset (100) is the first edge to meet: t = 1/4.
        val pin = edgePin(300f, 400f, halfW = 100f, halfTop = 50f, halfBottom = 100f)
        assertEquals(75f, pin.x, 0.01f)
        assertEquals(100f, pin.y, 0.01f)
    }
}

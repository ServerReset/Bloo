package com.bloo.bluelink.wear

import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.Offset
import kotlin.test.Test
import kotlin.test.assertEquals

/** The face's geometry and the fast hub-offset path are the same formula written twice, so they must agree. */
class FaceGeometryTest {
    private fun press(q: Int) = QuadrantPress(Animatable(0.5f)).apply { press(q, true) }

    @Test fun `the fast hub offset is the geometry's hub offset`() {
        for (q in 0..3) {
            val p = press(q)
            val g = FaceGeometry(384f, 384f, pxU = 1f, press = p)
            val fast = quadrantHubOffset(p, 384f, 384f, 1f)
            assertEquals(g.hub.x - g.centre.x, fast.x, 0.001f, "quadrant $q x")
            assertEquals(g.hub.y - g.centre.y, fast.y, 0.001f, "quadrant $q y")
        }
    }

    @Test fun `with nothing pressed the hub stays centred`() {
        val p = QuadrantPress(Animatable(0f))
        assertEquals(Offset.Zero, quadrantHubOffset(p, 384f, 384f, 1f))
        val g = FaceGeometry(384f, 384f, pxU = 1f, press = p)
        assertEquals(g.centre, g.hub)
    }
}

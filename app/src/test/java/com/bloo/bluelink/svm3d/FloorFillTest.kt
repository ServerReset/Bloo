package com.bloo.bluelink.svm3d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** The floor-fill guards: what it refuses to paint, and when it asks the model. */
class FloorFillTest {
    /** Fails if the model is asked at all -- the two guard cases must return before that. */
    private val unusedModel = object : Inpainter {
        override fun inpaint(rgb: ByteArray, hole: BooleanArray): ByteArray = error("the model is not needed")
    }

    /** A model that paints nothing: enough to see the guards pass and the output shape. */
    private val identityModel = object : Inpainter {
        override fun inpaint(rgb: ByteArray, hole: BooleanArray): ByteArray = rgb
    }

    private fun scene(n: Int, seen: BooleanArray, photo: IntArray, ground: IntArray) = SurroundScene(
        groundSize = n, groundExtent = 10.0, ground = ground, walls = emptyList(), vehicles = emptyList(),
        groundSeen = seen, groundPhoto = photo,
    )

    @Test fun `a scene without per-pixel data is left as it is`() {
        val ground = IntArray(4) { 0xFF112233.toInt() }
        assertSame(ground, FloorFill.fill(scene(2, BooleanArray(0), IntArray(0), ground), unusedModel))
    }

    @Test fun `a scene nobody saw is left as it is`() {
        val n = 8
        val ground = IntArray(n * n) { 0xFF112233.toInt() }
        assertSame(ground, FloorFill.fill(scene(n, BooleanArray(n * n), IntArray(n * n), ground), unusedModel))
    }

    @Test fun `a fully seen floor keeps its size`() {
        // Rim erosion means even a fully seen floor legitimately paints its edges, so this one gets a model.
        val n = 8
        val out = FloorFill.fill(
            scene(n, BooleanArray(n * n) { true }, IntArray(n * n) { 0xFF336699.toInt() }, IntArray(n * n)),
            identityModel,
        )
        assertEquals(n * n, out.size)
    }
}

package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which boxes still draw: any overlap with the window, plus a margin past each edge, on both axes. */
class NearWindowTest {
    private val windowW = 1000f
    private val windowH = 2000f
    private val margin = 50f

    private fun near(x: Float, y: Float, w: Float = 100f, h: Float = 100f) =
        isNearWindow(x, y, w, h, windowW, windowH, margin)

    @Test
    fun aBoxInsideTheWindowDraws() {
        assertTrue(near(400f, 800f))
    }

    @Test
    fun aBoxPartlyOnScreenToTheSideDraws() {
        assertTrue(near(-60f, 800f))
        assertTrue(near(950f, 800f))
    }

    @Test
    fun aBoxWithinTheMarginJustOutsideDraws() {
        assertTrue(near(-120f, 800f))
        assertTrue(near(1040f, 800f))
        assertTrue(near(400f, -120f))
        assertTrue(near(400f, 2040f))
    }

    @Test
    fun aBoxFullyOutsideTheWindowAndMarginDoesNotDraw() {
        assertFalse(near(-200f, 800f))
        assertFalse(near(1100f, 800f))
        assertFalse(near(400f, -200f))
        assertFalse(near(400f, 2100f))
    }

    @Test
    fun aPageSwipedFullyOffTheSideIsCulledEvenWhenItIsInTheVerticalBand() {
        // The garage pages move sideways: a card at the same height but a screen-width away draws nothing.
        assertFalse(near(-500f, 300f, w = 360f, h = 600f))
    }
}

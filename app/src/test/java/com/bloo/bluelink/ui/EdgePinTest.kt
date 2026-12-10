package com.bloo.bluelink.ui

import com.bloo.uicommon.EdgePinScale
import com.bloo.uicommon.edgePin
import kotlin.test.Test
import kotlin.test.assertEquals

class EdgePinTest {
    // A window 200px wide each side, 150px up, 250px down.
    private fun pin(x: Float, y: Float) = edgePin(x, y, halfW = 200f, halfTop = 150f, halfBottom = 250f)

    @Test
    fun insideTheWindowTheIconStaysPutAtFullSize() {
        val p = pin(120f, -90f)
        assertEquals(120f, p.x, 0.001f)
        assertEquals(-90f, p.y, 0.001f)
        assertEquals(1f, p.scale, 0.001f)
    }

    @Test
    fun justPastTheEdgeTheIconIsStillItsIcon() {
        // Exactly on the right edge: still inside.
        val p = pin(200f, 0f)
        assertEquals(200f, p.x, 0.001f)
        assertEquals(1f, p.scale, 0.001f)
    }

    @Test
    fun farOffTheCarIsPinnedOnTheEdgeOnItsOwnLine() {
        val p = pin(900f, 0f)
        assertEquals(200f, p.x, 0.001f)
        assertEquals(0f, p.y, 0.001f)
        assertEquals(EdgePinScale, p.scale, 0.001f)
    }

    @Test
    fun theBottomEdgeUsesTheBottomInset() {
        // Below the centre: the bottom half-height (250), not the top (150).
        val p = pin(0f, 900f)
        assertEquals(250f, p.y, 0.001f)
        assertEquals(0f, p.x, 0.001f)
    }

    @Test
    fun aDiagonalCarIsPinnedWhereItsLineMeetsTheWindow() {
        // Up and to the right, steeper than the window's corner: it meets the top edge, keeping its direction.
        val p = pin(300f, -600f)
        assertEquals(-150f, p.y, 0.001f)
        assertEquals(75f, p.x, 0.001f)
    }

    @Test
    fun aMapWithNoSizeLeavesTheCarWhereItIs() {
        val p = edgePin(500f, 0f, halfW = 0f, halfTop = 0f, halfBottom = 0f)
        assertEquals(500f, p.x, 0.001f)
        assertEquals(1f, p.scale, 0.001f)
    }
}

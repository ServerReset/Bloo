package com.bloo.uicommon

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The seam corner and the connected-button silhouette built from it. */
class ButtonGeometryTest {
    private val density = Density(1f)
    private val size = Size(100f, 100f)

    private fun cornerPx(c: androidx.compose.foundation.shape.CornerSize) = c.toPx(size, density)

    @Test fun `the seam corner runs from the idle nub to the morphed radius`() {
        assertEquals(10f, seamCorner(0f).toPx(size, density))
        assertEquals(16f, seamCorner(1f).toPx(size, density))
        assertEquals(13f, seamCorner(0.5f).toPx(size, density))
    }

    @Test fun `a lone button is round on every corner`() {
        val shape = connectedShape(first = true, last = true, outerPercent = 25, startSeamMorph = 0f, endSeamMorph = 1f)
        val corners = listOf(shape.topStart, shape.topEnd, shape.bottomStart, shape.bottomEnd).map(::cornerPx)
        assertEquals(1, corners.distinct().size) // seams are ignored at both ends
    }

    @Test fun `the first button is round on the start and seamed on the end`() {
        val shape = connectedShape(first = true, last = false, outerPercent = 25, startSeamMorph = 0f, endSeamMorph = 1f)
        assertEquals(cornerPx(shape.topStart), cornerPx(shape.bottomStart))
        assertEquals(cornerPx(shape.topEnd), cornerPx(shape.bottomEnd))
        assertEquals(16f, cornerPx(shape.topEnd))
        assertNotEquals(cornerPx(shape.topStart), cornerPx(shape.topEnd))
    }

    @Test fun `a middle button is seamed on both sides and the two seams are independent`() {
        val shape = connectedShape(first = false, last = false, outerPercent = 25, startSeamMorph = 0f, endSeamMorph = 1f)
        assertEquals(10f, cornerPx(shape.topStart))
        assertEquals(16f, cornerPx(shape.topEnd))
    }

    @Test fun `the last button is seamed on the start and round on the end`() {
        val shape = connectedShape(first = false, last = true, outerPercent = 25, startSeamMorph = 0f, endSeamMorph = 0f)
        assertEquals(10f, cornerPx(shape.topStart))
        assertEquals(cornerPx(shape.topEnd), cornerPx(shape.bottomEnd))
        assertNotEquals(cornerPx(shape.topStart), cornerPx(shape.topEnd))
    }
}

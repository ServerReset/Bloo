package com.bloo.uicommon

import androidx.compose.ui.unit.IntRect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Cameras that fill one bottom corner are found from whatever rectangles the system reports, whatever their size or side. */
class CornerCameraTest {
    private fun find(cutouts: List<IntRect>, width: Int = 360, height: Int = 374) = cornerCamera(width, height, cutouts, minStrip = 150, minHeight = 60)

    @Test fun lensesInABottomCornerAreFound() {
        val right = IntRect(190, 290, 340, 374)
        assertEquals(right, find(listOf(right)))
        val left = IntRect(20, 290, 170, 374)
        assertEquals(left, find(listOf(left)))
    }

    @Test fun separateLensAndFlashRectanglesAreTakenTogether() {
        val flash = IntRect(180, 330, 200, 350)
        val lenses = IntRect(210, 290, 350, 374)
        assertEquals(IntRect(180, 290, 350, 374), find(listOf(flash, lenses)))
    }

    @Test fun whereTheRowFitsEitherWayOrNeitherWayNothingChanges() {
        // A small hole in the middle (room both sides), a full band (room neither side), a top camera, and none at all.
        assertNull(find(listOf(IntRect(170, 300, 190, 374))))
        assertNull(find(listOf(IntRect(0, 300, 360, 374))))
        assertNull(find(listOf(IntRect(165, 10, 195, 40)), height = 880))
        assertNull(find(listOf(IntRect(190, 340, 360, 374))))
        assertNull(find(emptyList()))
    }
}

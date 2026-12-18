package com.bloo.uicommon

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The expressive shape scale: complete (every Material 1.5 slot filled) and growing. */
class BlooShapesTest {
    private val density = Density(1f)

    /** The corner radius in px at density 1, for comparing the scale's steps. */
    private fun RoundedCornerShape.radius(): Float = topStart.toPx(androidx.compose.ui.geometry.Size(1000f, 1000f), density)

    @Test fun `the scale is complete and grows`() {
        val s = ExpressiveShapes
        val radii = listOf(
            s.small, s.medium, s.large, s.largeIncreased, s.extraLarge, s.extraLargeIncreased, s.extraExtraLarge,
        ).map { (it as RoundedCornerShape).radius() }
        assertEquals(radii.sorted(), radii, "every step is at least the one before it")
        assertEquals(radii.distinct().size, radii.size, "and none repeats its neighbour")
    }

    @Test fun `the increased steps are filled, not Material's fallback`() {
        // Material's stock Shapes() defaults are not the app's scale: each increased slot must be
        // one of ours, between its neighbours.
        val s = ExpressiveShapes
        val large = (s.large as RoundedCornerShape).radius()
        val largeIncreased = (s.largeIncreased as RoundedCornerShape).radius()
        val extraLarge = (s.extraLarge as RoundedCornerShape).radius()
        val extraLargeIncreased = (s.extraLargeIncreased as RoundedCornerShape).radius()
        val extraExtraLarge = (s.extraExtraLarge as RoundedCornerShape).radius()
        assertTrue(largeIncreased > large, "$largeIncreased > $large")
        assertTrue(extraLarge > largeIncreased, "$extraLarge > $largeIncreased")
        assertTrue(extraLargeIncreased > extraLarge, "$extraLargeIncreased > $extraLarge")
        assertTrue(extraExtraLarge > extraLargeIncreased, "$extraExtraLarge > $extraLargeIncreased")
    }
}

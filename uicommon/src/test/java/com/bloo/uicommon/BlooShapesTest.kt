package com.bloo.uicommon

import androidx.compose.material3.Shapes
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

/** Material's shape scale speaks the app's corners and no others, with no slot left to Material's stock radius. */
class BlooShapesTest {
    private fun Shapes.slots() = listOf(extraSmall, small, medium, large, largeIncreased, extraLarge, extraLargeIncreased, extraExtraLarge)

    @Test fun `every slot is one of the app's shapes`() {
        val ours = setOf(SmallShape, PanelShape, CardShape)
        ExpressiveShapes.slots().forEach { assertTrue(it in ours, "$it is not one of the app's shapes") }
        assertEquals(ours, ExpressiveShapes.slots().toSet())
    }

    @Test fun `corners step down going inward`() {
        assertTrue(BlooShape.CardCorner > BlooShape.InnerCorner)
        assertTrue(BlooShape.InnerCorner > BlooShape.SmallCorner)
    }
}

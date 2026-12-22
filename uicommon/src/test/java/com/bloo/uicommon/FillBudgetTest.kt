package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FillBudgetTest {
    @Test
    fun capsTheTotalPebblesComposedInOneFrame() {
        val budget = FillBudget(perFrame = 2)
        assertTrue(budget.claim(10))
        assertTrue(budget.claim(10))
        assertFalse(budget.claim(10), "third pebble in the same frame must wait")
    }

    @Test
    fun theNextFrameStartsFresh() {
        val budget = FillBudget(perFrame = 1)
        assertTrue(budget.claim(10))
        assertFalse(budget.claim(10))
        assertTrue(budget.claim(20))
        assertFalse(budget.claim(20))
    }

    @Test
    fun anOldFrameNumberNeverLeaksIntoANewerOne() {
        val budget = FillBudget(perFrame = 3)
        assertTrue(budget.claim(5))
        assertTrue(budget.claim(5))
        assertTrue(budget.claim(5))
        assertFalse(budget.claim(5))
        // A frame timestamp going backwards (a different clock) still resets rather than sticking.
        assertTrue(budget.claim(4))
    }
}

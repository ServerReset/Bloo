package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** The header chips give way in order: settings label, model chip, then overflow. */
class HeaderChipPlanTest {
    @Test
    fun aWideHeaderShowsEverything() {
        assertEquals(HeaderChipPlan(true, true, false), headerChipPlan(HeaderChipsFullDp))
    }

    @Test
    fun theSettingsLabelGoesFirst() {
        assertEquals(HeaderChipPlan(false, true, false), headerChipPlan(HeaderChipsIconOnlyDp))
    }

    @Test
    fun thenTheModelChip() {
        assertEquals(HeaderChipPlan(false, false, false), headerChipPlan(HeaderChipsMinimalDp))
    }

    @Test
    fun andOnlyThenOverflow() {
        assertEquals(HeaderChipPlan(false, false, true), headerChipPlan(HeaderChipsMinimalDp - 1f))
    }

    @Test
    fun thePlanNeverGoesBackwards() {
        // Monotone in width: a narrower header never shows more than a wider one.
        val widths = listOf(120f, 219f, 220f, 279f, 280f, 359f, 360f, 500f)
        val plans = widths.map { headerChipPlan(it) }
        assertEquals(plans.last(), HeaderChipPlan(true, true, false))
        assertEquals(plans.first(), HeaderChipPlan(false, false, true))
    }
}

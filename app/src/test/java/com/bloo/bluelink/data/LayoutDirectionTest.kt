package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LayoutDirectionTest {
    @Test
    fun explicitOverrideWinsOverEverything() {
        assertTrue(effectiveRtl(systemRtl = false, handMode = "right", layoutDirection = "rtl"))
        assertFalse(effectiveRtl(systemRtl = true, handMode = "left", layoutDirection = "ltr"))
    }

    @Test
    fun handModeAppliesWhenDirectionIsAuto() {
        assertTrue(effectiveRtl(systemRtl = false, handMode = "left", layoutDirection = "auto"))
        assertFalse(effectiveRtl(systemRtl = true, handMode = "right", layoutDirection = "auto"))
    }

    @Test
    fun autoAtBothLevelsFollowsTheSystem() {
        assertTrue(effectiveRtl(systemRtl = true, handMode = "auto", layoutDirection = "auto"))
        assertFalse(effectiveRtl(systemRtl = false, handMode = "auto", layoutDirection = "auto"))
        // Unknown stored values behave as auto, never crash or mirror by accident.
        assertTrue(effectiveRtl(systemRtl = true, handMode = "bogus", layoutDirection = "bogus"))
    }
}

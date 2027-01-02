package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** The size setting scales text on a phone, and whole controls on a cover screen. */
class ThemeDensityTest {
    @Test fun aPhoneScalesTextAndLeavesControls() {
        val d = themeDensity(density = 3f, fontScale = 1f, uiScale = 0.8f, windowHeightPx = 2700)
        assertEquals(3f, d.density.density)
        assertEquals(0.8f, d.density.fontScale)
        assertEquals(0.8f, d.spaceScale)
    }

    @Test fun aCoverScreenScalesEverythingOnce() {
        val d = themeDensity(density = 3f, fontScale = 1f, uiScale = 0.8f, windowHeightPx = 1100)
        assertEquals(3f * 0.8f, d.density.density)
        assertEquals(1f, d.density.fontScale)
        assertEquals(1f, d.spaceScale)
    }
}

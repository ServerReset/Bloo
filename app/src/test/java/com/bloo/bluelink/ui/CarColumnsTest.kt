package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** How many cars share a window: one on a phone, more as the window widens, up to four on a desktop-sized one. */
class CarColumnsTest {
    @Test fun aPhoneShowsOneCar() {
        assertEquals(1, carColumnsFor(360f))
        assertEquals(1, carColumnsFor(599f))
    }

    @Test fun aTabletShowsTwoThenThree() {
        assertEquals(2, carColumnsFor(600f))
        assertEquals(2, carColumnsFor(899f))
        assertEquals(2, carColumnsFor(1079f))
        assertEquals(3, carColumnsFor(1080f))
        assertEquals(3, carColumnsFor(1499f))
    }

    @Test fun threeOrMoreCarsAreNeverNarrowerThanAPhone() {
        for (width in 1080..3000) {
            val columns = carColumnsFor(width.toFloat())
            assertTrue(width / columns >= 360, "$columns cars at $width dp")
        }
    }

    @Test fun aDesktopWindowShowsFour() {
        assertEquals(4, carColumnsFor(1500f))
        assertEquals(4, carColumnsFor(2560f))
    }

    @Test
    fun xrStaysAtTwoCarsUntilThePanelIsWide() {
        assertEquals(2, carColumnsFor(640f, xr = true))
        assertEquals(2, carColumnsFor(1024f, xr = true))
        assertEquals(3, carColumnsFor(1280f, xr = true))
        // Without XR the same widths keep the normal rules.
        assertEquals(2, carColumnsFor(1024f))
        assertEquals(3, carColumnsFor(1100f))
    }
}

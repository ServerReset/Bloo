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

    @Test fun aWindowDraggedBackAndForthOverAnEdgeKeepsItsLayout() {
        var at = garageLayout(590f, slots = 3, xr = false, previous = null)
        assertEquals(GarageLayout(1, split = false), at)
        at = garageLayout(601f, 3, false, at)
        assertEquals(GarageLayout(2, split = false), at)
        for (width in listOf(598f, 602f, 580f, 577f)) assertEquals(at, garageLayout(width, 3, false, at), "at $width dp")
        assertEquals(1, garageLayout(575f, 3, false, at).cars)
    }

    @Test fun oneCarSplitsAtTheThresholdAndNeverRestsHalfWay() {
        val phone = garageLayout(411f, slots = 1, xr = false, previous = null)
        val unfolded = garageLayout(600f, 1, false, phone)
        assertEquals(GarageLayout(1, split = true), unfolded)
        assertEquals(unfolded, garageLayout(590f, 1, false, unfolded))
        assertEquals(phone, garageLayout(560f, 1, false, unfolded))
    }

    @Test fun aFoldJumpsStraightToItsLayout() {
        val wide = garageLayout(1600f, slots = 4, xr = false, previous = null)
        assertEquals(1, garageLayout(360f, 4, false, wide).cars)
        assertEquals(4, garageLayout(1600f, 4, false, garageLayout(360f, 4, false, wide)).cars)
    }

    @Test fun thePebbleBeingReadKeepsItsPlaceWhenThoseAboveReWrap() {
        val rows = ReflowRows()
        listOf(100, 100, 100).forEachIndexed { i, h -> rows.report("p$i", i, h) }
        assertEquals(0, rows.grownAbove(read = 250, gap = 10))
        listOf(130, 120, 150).forEachIndexed { i, h -> rows.report("p$i", i, h) }
        // The first two rows were wholly above; the third is the one being read, so it grows downward.
        assertEquals(50, rows.grownAbove(read = 250, gap = 10))
        rows.report("p0", 0, 200)
        assertEquals(0, rows.grownAbove(read = -20, gap = 10), "at the top nothing is above")
    }
}

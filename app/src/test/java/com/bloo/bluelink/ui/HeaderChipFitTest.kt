package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertContentEquals

class HeaderChipFitTest {
    // In display order: model, powertrain, odometer, battery, updated.
    private val widths = intArrayOf(90, 60, 110, 80, 100)
    private val priority = intArrayOf(1, 0, 3, 4, 2)

    private fun fit(room: Int) = chipsThatFit(widths, priority, room, gap = 10)

    @Test fun aWideRowShowsEverything() = assertContentEquals(booleanArrayOf(true, true, true, true, true), fit(500))

    @Test fun theExtrasGoFirst() = assertContentEquals(booleanArrayOf(true, true, false, false, true), fit(280))

    @Test fun aNarrowRowKeepsThePowertrainAndTheModel() = assertContentEquals(booleanArrayOf(true, true, false, false, false), fit(170))

    @Test fun thePowertrainIsAlwaysShown() = assertContentEquals(booleanArrayOf(false, true, false, false, false), fit(10))
}

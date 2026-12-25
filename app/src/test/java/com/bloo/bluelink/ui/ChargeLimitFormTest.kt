package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** The charge limit rows give up their label's place before they wrap it, and their second half before they cut a value. */
class ChargeLimitFormTest {
    private fun form(room: Float, label: Float = 120f) = chargeLimitForm(room, label, valueHalf = 100f, setHalf = 70f, gap = 8f)

    @Test
    fun theLabelStaysInsideOnlyWhereItFitsOnOneLine() {
        assertEquals(ChargeLimitForm.OneLine, form(298f))
        assertEquals(ChargeLimitForm.LabelAbove, form(297f))
    }

    @Test
    fun theHalvesShareALineWhileBothFitWhole() {
        assertEquals(ChargeLimitForm.LabelAbove, form(170f))
        assertEquals(ChargeLimitForm.Stacked, form(169f))
    }

    @Test
    fun aLongerNeighbourDecidesForBoth() {
        val labels = listOf(100f, 130f)
        val room = 290f
        assertEquals(ChargeLimitForm.OneLine, form(room, labels.first()))
        assertEquals(ChargeLimitForm.LabelAbove, form(room, labels.max()))
    }
}

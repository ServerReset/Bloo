package com.bloo.bluelink.widget

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WidgetFitTest {
    private val detail = "Limit 80%   ·   Odo 12,480 mi   ·   Service 300 mi"

    @Test fun aDetailLineThatFitsComesBackUnchanged() {
        assertEquals(detail, fitDetail(detail, maxChars = 200f))
    }

    @Test fun theTrailingPartsGoFirstAndNoPartIsCut() {
        assertEquals("Limit 80%   ·   Odo 12,480 mi", fitDetail(detail, maxChars = 30f))
        assertEquals("Limit 80%", fitDetail(detail, maxChars = 15f))
    }

    @Test fun theFirstPartIsAlwaysKept() {
        assertEquals("Limit 80%", fitDetail(detail, maxChars = 1f))
    }

    @Test fun aSideReadoutKeepsItsNameAndRefreshButton() {
        // 330x180 with five controls: the grid takes two columns so the readout keeps room for "My Car" and the refresh button.
        val plan = planWidget(330f, 180f, 1f, false, valueChars = 3, actionCount = 5)
        assertEquals(WidgetArrangement.SIDE, plan.arrangement)
        assertEquals(2, plan.gridColumns)
        assertTrue(plan.refresh, "$plan")
    }
}

package com.bloo.uicommon

import androidx.compose.ui.unit.IntRect
import kotlin.test.Test
import kotlin.test.assertEquals

class CutoutLaneTest {
    private fun lane(vararg cutouts: IntRect, min: Int = 80) =
        bottomLane(width = 360, height = 374, navBottom = 0, rowHeight = 70, minWidth = min, cutouts = cutouts.toList())

    @Test fun noCameraLeavesTheWholeWidth() = assertEquals(BottomLane(0, 360, 0), lane())

    @Test fun aCornerCameraLeavesTheRowBesideIt() {
        assertEquals(BottomLane(0, 200, 0), lane(IntRect(200, 290, 360, 374)))
        assertEquals(BottomLane(160, 360, 0), lane(IntRect(0, 290, 160, 374)))
    }

    @Test fun twoLensesTakeTheWidestGapBetweenThem() =
        assertEquals(BottomLane(100, 280, 0), lane(IntRect(40, 310, 100, 374), IntRect(280, 310, 340, 374)))

    @Test fun aRowTooWideForAnyGapMovesAboveTheCamera() =
        assertEquals(BottomLane(0, 360, 84), lane(IntRect(120, 290, 240, 374), min = 200))

    @Test fun aCameraAtTheTopDoesNotMoveTheBottomRow() = assertEquals(BottomLane(0, 360, 0), lane(IntRect(150, 0, 210, 40)))
}

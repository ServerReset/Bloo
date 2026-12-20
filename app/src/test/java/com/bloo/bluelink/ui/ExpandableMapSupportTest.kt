package com.bloo.bluelink.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The full-screen map's pure geometry: [visibleBand] (where map content may show as it opens),
 * [mapBarMode] (which bottom bar state a selection is in) and [openingPan] (the pan that keeps
 * the car in place as the card map opens into the sheet, clamped so it never opens hidden).
 */
class ExpandableMapSupportTest {

    @Test fun visibleBandRunsFromClosedBarsToTheWholeLayer() {
        val root = Offset(0f, 100f)
        // Closed (t=0): between the status bar bottom and the search clearance, in layer coords.
        assertEquals(50f to 700f, visibleBand(root, windowH = 800f, statusTop = 150f, searchClear = 0f, t = 0f))
        // Open (t=1): the whole layer.
        assertEquals(0f to 700f, visibleBand(root, windowH = 800f, statusTop = 150f, searchClear = 0f, t = 1f))
        // Halfway: both edges halfway there; a search clearance pulls only the closed bottom up.
        assertEquals(25f to 650f, visibleBand(root, windowH = 800f, statusTop = 150f, searchClear = 100f, t = 0.5f))
        // Unknown root: measured from the window top.
        assertEquals(150f to 800f, visibleBand(null, windowH = 800f, statusTop = 150f, searchClear = 0f, t = 0f))
    }

    @Test fun mapBarModeNothingSelectedIsAlwaysTheHandle() {
        assertEquals(MapBarMode.Handle, mapBarMode(selected = false, detailsOpen = false))
        assertEquals(MapBarMode.Handle, mapBarMode(selected = false, detailsOpen = true))
        assertEquals(MapBarMode.Line, mapBarMode(selected = true, detailsOpen = false))
        assertEquals(MapBarMode.Details, mapBarMode(selected = true, detailsOpen = true))
    }

    @Test fun openingPanKeepsACenteredCardCentred() {
        // Card centred horizontally at the sheet's middle height (57.5% of the window): no pan.
        val rect = Rect(left = 300f, top = 475f, right = 700f, bottom = 675f) // centre (500, 575)
        assertEquals(0f to 0f, openingPan(rect, width = 1000f, height = 1000f, scale = 1f))
    }

    @Test fun openingPanPansByTheCardsOffsetFromTheMiddleDividedByScale() {
        // Centre x at 600 (100 right of middle), centre y at 575 (the sheet middle): dx = 100 / scale.
        val rect = Rect(left = 400f, top = 475f, right = 800f, bottom = 675f)
        assertEquals(100f to 0f, openingPan(rect, width = 1000f, height = 1000f, scale = 1f))
        assertEquals(200f to 0f, openingPan(rect, width = 1000f, height = 1000f, scale = 0.5f))
        // Scale below the 0.5 floor clamps to the floor, it does not explode the pan.
        assertEquals(200f to 0f, openingPan(rect, width = 1000f, height = 1000f, scale = 0.1f))
    }

    @Test fun openingPanClampsThePinIntoTheSheetsClearMiddle() {
        // A card hard against the left edge: its centre clamps to 20% of the width.
        val leftEdge = Rect(left = 0f, top = 475f, right = 100f, bottom = 675f)
        assertEquals(-300f to 0f, openingPan(leftEdge, width = 1000f, height = 1000f, scale = 1f))
        // A card hard against the top: its pin clamps to 33% of the height (sheet top 15% + 18%),
        // so dy = (330 - 575) / 1.
        val topEdge = Rect(left = 450f, top = 0f, right = 550f, bottom = 200f)
        assertEquals(0f to -245f, openingPan(topEdge, width = 1000f, height = 1000f, scale = 1f))
    }

    @Test fun openingPanIsZeroWhenTheCardIsMostlyOffScreen() {
        val offTop = Rect(left = 400f, top = -500f, right = 600f, bottom = -100f)
        assertEquals(0f to 0f, openingPan(offTop, width = 1000f, height = 1000f, scale = 1f))
        val flat = Rect(left = 400f, top = 500f, right = 600f, bottom = 500f)
        assertEquals(0f to 0f, openingPan(flat, width = 1000f, height = 1000f, scale = 1f))
    }
}

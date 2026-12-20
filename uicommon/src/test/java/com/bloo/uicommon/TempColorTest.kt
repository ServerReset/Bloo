package com.bloo.uicommon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.bloo.bluelink.data.BlooColors
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [tempColorAt] is pure so its ramp stops are testable: the canonical cool/mid/hot colors at the
 * range ends and middle, clamped outside, halfway blends in between. The phone and the watch
 * sliders both take their temperature accent from here.
 */
class TempColorTest {

    private val cool = Color(BlooColors.cool)
    private val mid = Color(BlooColors.tempMid)
    private val warm = Color(BlooColors.tempHot)

    @Test fun stopsAreExactAtTheEndsAndMiddle() {
        assertEquals(cool, tempColorAt(62)) // range start
        assertEquals(mid, tempColorAt(72)) // the middle of 62..82
        assertEquals(warm, tempColorAt(82)) // range end
    }

    @Test fun outsideTheRangeClampsToTheEndStops() {
        assertEquals(cool, tempColorAt(40))
        assertEquals(warm, tempColorAt(100))
    }

    @Test fun betweenStopsItBlendsHalfwayAtQuarterPoints() {
        assertEquals(lerp(cool, mid, 0.5f), tempColorAt(67)) // quarter of the range
        assertEquals(lerp(mid, warm, 0.5f), tempColorAt(77)) // three quarters
    }

    @Test fun aCustomRangeMovesTheStops() {
        assertEquals(cool, tempColorAt(60, rangeStart = 60f, rangeEnd = 80f))
        assertEquals(mid, tempColorAt(70, rangeStart = 60f, rangeEnd = 80f))
        assertEquals(warm, tempColorAt(80, rangeStart = 60f, rangeEnd = 80f))
        assertEquals(warm, tempColorAt(99, rangeStart = 60f, rangeEnd = 80f))
    }
}

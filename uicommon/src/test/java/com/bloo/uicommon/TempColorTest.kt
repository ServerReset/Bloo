package com.bloo.uicommon

import androidx.compose.ui.graphics.Color
import com.bloo.bluelink.data.BlooColors
import kotlin.test.Test
import kotlin.test.assertEquals

/** The temperature ramp: the brand's three stops and the clamp outside them. */
class TempColorTest {
    private val cool = Color(BlooColors.cool)
    private val mid = Color(BlooColors.tempMid)
    private val warm = Color(BlooColors.tempHot)

    @Test fun `the ends and the middle are the brand's stops`() {
        assertEquals(cool, tempColorAt(62))
        assertEquals(mid, tempColorAt(72))
        assertEquals(warm, tempColorAt(82))
    }

    @Test fun `outside the range is clamped to its ends`() {
        assertEquals(cool, tempColorAt(40))
        assertEquals(warm, tempColorAt(100))
    }

    @Test fun `a custom range moves the stops`() {
        assertEquals(cool, tempColorAt(60, rangeStart = 60f, rangeEnd = 80f))
        assertEquals(warm, tempColorAt(80, rangeStart = 60f, rangeEnd = 80f))
    }
}

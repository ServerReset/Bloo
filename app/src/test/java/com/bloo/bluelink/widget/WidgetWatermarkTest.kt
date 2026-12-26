package com.bloo.bluelink.widget

import kotlin.test.assertEquals
import org.junit.Test

class WidgetWatermarkTest {
    @Test fun `a side layout keeps the faint car on the readout's half, off the control grid`() {
        assertEquals(165f, faintCarEndInsetDp(WidgetArrangement.SIDE, 330f))
        assertEquals(125f, faintCarEndInsetDp(WidgetArrangement.SIDE, 250f))
    }

    @Test fun `stacked and minimal layouts have no grid beside the readout, so the car spans the widget`() {
        assertEquals(0f, faintCarEndInsetDp(WidgetArrangement.STACK, 330f))
        assertEquals(0f, faintCarEndInsetDp(WidgetArrangement.MINIMAL, 330f))
        assertEquals(0f, faintCarEndInsetDp(null, 330f))
    }
}

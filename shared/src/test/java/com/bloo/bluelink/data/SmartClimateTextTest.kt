package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals

/** The smart-climate words: the plan's label and the watch's compact hint, in either unit. */
class SmartClimateTextTest {
    @Test fun `each mode has its own verb`() {
        assertEquals("Heat to 72°F", smartClimateLabelFor(SmartClimateMode.HEAT, 72, fahrenheit = true))
        assertEquals("Cool to 72°F", smartClimateLabelFor(SmartClimateMode.COOL, 72, fahrenheit = true))
        assertEquals("Hold at 72°F", smartClimateLabelFor(SmartClimateMode.HOLD, 72, fahrenheit = true))
    }

    @Test fun `the label converts when the person reads Celsius`() {
        assertEquals("Heat to 22°C", smartClimateLabelFor(SmartClimateMode.HEAT, 72, fahrenheit = false))
    }

    @Test fun `the hint adds the outside temperature`() {
        assertEquals("Cool to 62°F · 88°F outside", smartClimateHintFor(SmartClimateMode.COOL, 62, ambientF = 88, fahrenheit = true))
    }
}

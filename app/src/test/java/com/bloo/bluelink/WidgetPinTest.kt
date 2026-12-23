package com.bloo.bluelink

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Only the widget extra asks for the pin dialog. */
class WidgetPinTest {
    @Test
    fun onlyTheWidgetExtraAsks() {
        assertTrue(wantsWidgetPin("widget"))
        assertFalse(wantsWidgetPin(null))
        assertFalse(wantsWidgetPin("something-else"))
    }
}

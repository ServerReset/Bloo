package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The plug kind comes only from batteryPlugin (DC fast or AC). A 120 V Level 1 session plugs in as AC (2), so the
 * app must never add a "level 2" claim the car does not report.
 */
class ChargerLabelTest {

    @Test fun acPlugIsAcWithNoLevelNumber() {
        assertEquals("AC", plugKind(2)?.short)
    }

    @Test fun dcPlugIsDcFast() {
        assertEquals("DC", plugKind(1)?.short)
    }

    @Test fun unplugOrUnreportedHasNoKind() {
        for (plugin in listOf(0, 3, null)) {
            assertNull(plugKind(plugin), "batteryPlugin=$plugin must not produce a plug kind")
        }
    }
}

package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The charger label comes only from batteryPlugin (DC fast or AC). A 120 V Level 1 session plugs in as AC (2), so the
 * label must never add a "level 2" claim the car does not report.
 */
class ChargerLabelTest {

    @Test fun acPlugIsAcWithNoLevelNumber() {
        assertEquals("AC", plugKind(2)?.short)
        assertEquals("AC", chargerLabel(2))
    }

    @Test fun dcPlugIsDcFast() {
        assertEquals("DC", plugKind(1)?.short)
        assertEquals("DC fast", chargerLabel(1))
    }

    @Test fun unplugOrUnreportedShowsNoLabel() {
        for (plugin in listOf(0, 3, null)) {
            assertNull(chargerLabel(plugin), "batteryPlugin=$plugin must not produce a charger label")
            assertNull(plugKind(plugin), "batteryPlugin=$plugin must not produce a plug kind")
        }
    }
}

package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Short state words shared by the phone and the watch -- and null is always "the car did not say". */
class StatusLabelsTest {
    @Test fun `doors say locked or unlocked, and nothing when unreported`() {
        assertEquals("Locked", doorLockLabel(true))
        assertEquals("Unlocked", doorLockLabel(false))
        assertNull(doorLockLabel(null))
    }

    @Test fun `the engine says running or parked, and nothing when unreported`() {
        assertEquals("Running", engineLabel(true))
        assertEquals("Parked", engineLabel(false))
        assertNull(engineLabel(null))
    }

    @Test fun `climate and charging are plain on-off words`() {
        assertEquals("Climate on", climateLabel(true))
        assertEquals("Climate off", climateLabel(false))
        assertEquals(CHARGING_WORD, chargingLabel(true))
        assertEquals("Not charging", chargingLabel(false))
    }

    @Test fun `the feel slider names its three answers`() {
        assertEquals("Colder", feelLabel(-1))
        assertEquals("Normal", feelLabel(0))
        assertEquals("Hotter", feelLabel(1))
    }
}

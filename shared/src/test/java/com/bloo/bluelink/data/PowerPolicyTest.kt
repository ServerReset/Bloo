package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PowerPolicyTest {
    @Test fun normalDevice_runsFull() {
        val p = PowerPolicy.of(DeviceState())
        assertFalse(p.lean); assertFalse(p.batterySaver)
        assertTrue(p.blurBackdrops && p.bouncySprings && p.ambientMotion && p.prefetchMapTiles && p.autoSummarize && p.highAccuracyLocation)
        assertEquals(1, p.pollIntervalMultiplier)
    }

    @Test fun batterySaver_runsLean_andReportsTheDeviceFlag() {
        val p = PowerPolicy.of(DeviceState(batterySaver = true))
        assertTrue(p.lean); assertTrue(p.batterySaver)
        assertFalse(p.blurBackdrops || p.bouncySprings || p.ambientMotion || p.prefetchMapTiles || p.autoSummarize || p.highAccuracyLocation)
        assertEquals(3, p.pollIntervalMultiplier)
    }

    @Test fun theWearersOwnSwitch_runsLean_butIsNotBatterySaver() {
        val p = PowerPolicy.of(DeviceState(manualLean = true))
        assertTrue(p.lean); assertFalse(p.batterySaver)
        assertFalse(p.blurBackdrops || p.bouncySprings || p.ambientMotion)
    }

    @Test fun thermalThrottling_runsLean_butIsNotBatterySaver() {
        val p = PowerPolicy.of(DeviceState(thermalThrottled = true))
        assertTrue(p.lean); assertFalse(p.batterySaver)
    }

    /**
     * Frames missing 60 Hz cut only ambient motion: the glass stays (the governor steps the refresh rate down
     * instead), and springs, polling, location and the rest stay as they were.
     */
    @Test fun struggling_setsOnlyAmbientMotionAside() {
        val p = PowerPolicy.of(DeviceState(struggling = true))
        assertFalse(p.lean); assertTrue(p.struggling)
        assertTrue(p.blurBackdrops, "the glass is never dropped for a missed frame")
        assertFalse(p.ambientMotion)
        assertTrue(p.bouncySprings && p.prefetchMapTiles && p.autoSummarize && p.highAccuracyLocation)
        assertEquals(1, p.pollIntervalMultiplier)
    }
}

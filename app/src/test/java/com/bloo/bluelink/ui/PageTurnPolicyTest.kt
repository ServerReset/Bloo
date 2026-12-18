package com.bloo.bluelink.ui

import com.bloo.bluelink.data.DeviceState
import com.bloo.bluelink.data.PowerPolicy
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PageTurnPolicyTest {
    private val normal = PowerPolicy.of(DeviceState())

    /** The owner rule: a missed frame never drops the glass or the effects while swiping. */
    @Test
    fun aMissedFrameNeverDropsThePageTurn() {
        assertTrue(pageTurnPullBack(1, false, PowerPolicy.of(DeviceState(struggling = true))))
    }

    @Test
    fun realRestrictionsStillDropIt() {
        assertFalse(pageTurnPullBack(1, false, PowerPolicy.of(DeviceState(manualLean = true))), "Battery Saver / manual lean")
        assertFalse(pageTurnPullBack(1, false, PowerPolicy.of(DeviceState(lowTier = true))), "mid-range hardware")
        assertFalse(pageTurnPullBack(1, true, normal), "reduce motion")
        assertFalse(pageTurnPullBack(2, false, normal), "the grid shares one offset")
        assertFalse(pageTurnPullBack(1, false, normal, fx = false), "the debug switch")
    }
}

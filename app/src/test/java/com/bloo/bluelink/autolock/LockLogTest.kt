package com.bloo.bluelink.autolock

import com.bloo.bluelink.data.BlueLinkException
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.LockLog
import com.bloo.bluelink.data.VehicleStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LockLogTest {
    private val reported = VehicleStatus(doorLock = true, engine = false, dateTime = "20261129120000")

    @Test fun aStatusLineSaysWhatTheCarSaidAndHowOldItIs() {
        val line = LockLog.status(reported, now = 1_795_953_600_000L + 90_000L)
        assertTrue("lock=true" in line && "engine=false" in line, line)
        assertTrue("report=90s old" in line, line)
        assertEquals("no status", LockLog.status(null))
        assertTrue("unknown age" in LockLog.status(VehicleStatus(doorLock = false)))
    }

    @Test fun aRefusalByTheCarIsMarked() {
        assertEquals("BlueLinkException: nope (car refused)", LockLog.failure(BlueLinkException("nope", carRefused = true)))
    }

    @Test fun onlyDoorActionsAreTraced() {
        assertTrue(LockLog.isDoorAction(CarAction.LOCK) && LockLog.isDoorAction(CarAction.UNLOCK) && LockLog.isDoorAction(CarAction.TOGGLE_LOCK))
        assertTrue(!LockLog.isDoorAction(CarAction.FLASH_LIGHTS))
    }
}

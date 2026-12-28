package com.bloo.bluelink.autolock

import com.bloo.bluelink.data.CarCommandResult
import com.bloo.bluelink.data.VehicleStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What AutoLock does with the car's status, and how a failed lock is retried. */
class LockPolicyTest {
    @Test fun anUnlockedCarIsLocked() {
        assertEquals(LockDecision.Lock, LockPolicy.decide(VehicleStatus(doorLock = false, engine = false)))
        assertEquals(LockDecision.Lock, LockPolicy.decide(VehicleStatus(doorLock = false)), "engine not reported")
    }

    @Test fun aLockStateTheCarHasNotReportedIsLockedToo() {
        assertEquals(LockDecision.Lock, LockPolicy.decide(VehicleStatus(doorLock = null, engine = false)))
    }

    @Test fun aLockedCarIsLeftAlone() {
        assertEquals(SkipReason.ALREADY_LOCKED, (LockPolicy.decide(VehicleStatus(doorLock = true)) as LockDecision.Skip).kind)
    }

    @Test fun skipKindsNameThePolicyReason() {
        assertEquals(SkipReason.ENGINE_RUNNING, (LockPolicy.decide(VehicleStatus(engine = true)) as LockDecision.Skip).kind)
        assertEquals("Already locked", SkipReason.ALREADY_LOCKED.sentence)
        assertEquals("Engine running", SkipReason.ENGINE_RUNNING.sentence)
        assertEquals("Car is moving", SkipReason.CAR_MOVING.sentence)
    }

    @Test fun aRunningCarIsLeftAlone() {
        assertTrue(LockPolicy.decide(VehicleStatus(doorLock = false, engine = true)) is LockDecision.Skip)
        assertTrue(LockPolicy.decide(VehicleStatus(doorLock = null, engine = true)) is LockDecision.Skip)
    }

    private fun failed(message: String? = null, refused: Boolean = false) = CarCommandResult("V", "lock", ok = false, message = message, refused = refused)

    @Test fun aFailedLockIsTriedThreeTimesInAll() {
        assertEquals(2_500L, LockRetry.nextDelayMs(failed("timeout"), attempt = 1))
        assertEquals(5_000L, LockRetry.nextDelayMs(failed("timeout"), attempt = 2))
        assertNull(LockRetry.nextDelayMs(failed("timeout"), attempt = 3))
        assertEquals(2_500L, LockRetry.nextDelayMs(null, attempt = 1), "no response at all is retried")
    }

    @Test fun aLockThatWorkedIsNotRetried() {
        assertNull(LockRetry.nextDelayMs(CarCommandResult("V", "lock", ok = true), attempt = 1))
    }

    @Test fun retryingIsSkippedWhenItCannotHelp() {
        assertNull(LockRetry.nextDelayMs(failed(refused = true), attempt = 1), "already being sent by another path")
        assertNull(LockRetry.nextDelayMs(failed("You have exceeded the daily remote service request limit"), attempt = 1))
        assertTrue(LockRetry.isLimit("Daily LIMIT reached"))
    }

    // GitHub issue #15: the pre-lock check reads the server's cached status, which can predate the drive's end.
    private val departed = 1_795_953_600_000L // 2026-11-29T12:00:00Z

    @Test fun aLockedReportFromBeforeTheDriveDoesNotStopTheLock() {
        val morning = VehicleStatus(doorLock = true, dateTime = "20261129070000")
        assertEquals(LockDecision.Lock, LockPolicy.decide(morning, departed))
        val midDrive = VehicleStatus(doorLock = false, engine = true, dateTime = "20261129113000")
        assertEquals(LockDecision.Lock, LockPolicy.decide(midDrive, departed), "a report from mid-drive says nothing about now")
    }

    @Test fun aLockedReportFromBeforeYouLeftDoesNotStopTheLock() {
        val keyOff = VehicleStatus(doorLock = true, dateTime = "20261129115800") // two minutes before the disconnect
        assertEquals(LockDecision.Lock, LockPolicy.decide(keyOff, departed))
    }

    @Test fun aLockedReportFromAfterYouLeftIsTrusted() {
        val fob = VehicleStatus(doorLock = true, dateTime = "20261129120020")
        assertEquals(SkipReason.ALREADY_LOCKED, (LockPolicy.decide(fob, departed) as LockDecision.Skip).kind)
    }

    @Test fun aRunningEngineAtKeyOffStillHoldsTheLock() {
        val running = VehicleStatus(doorLock = false, engine = true, dateTime = "20261129120100")
        assertTrue(LockPolicy.decide(running, departed) is LockDecision.Skip)
    }

    @Test fun aReportWithNoTimeCannotHoldTheLockBack() {
        assertEquals(LockDecision.Lock, LockPolicy.decide(VehicleStatus(doorLock = true), departed))
    }
}

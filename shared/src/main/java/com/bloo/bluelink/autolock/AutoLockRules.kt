package com.bloo.bluelink.autolock

import com.bloo.bluelink.data.CarCommandResult
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.isDriving
import com.bloo.bluelink.data.reportedAtMillis
import kotlinx.coroutines.delay

/** Outcome of evaluating a status snapshot against the auto-lock policy. */
sealed interface LockDecision {
    data object Lock : LockDecision
    data class Skip(val reason: String) : LockDecision
}

/** Pure policy: should AutoLock lock, given this status? Ported from i5-AutoLock's `LockPolicy`. */
object LockPolicy {
    /**
     * Open doors/windows and an unreported lock state don't stop the lock (locking is harmless); only a running engine does,
     * since someone else may be driving.
     */
    fun decide(status: VehicleStatus, departedAtMillis: Long? = null): LockDecision {
        val reportedAt = status.reportedAtMillis()
        // A report taken before the departure that shows the car in use describes the drive, not the parked car -- and
        // mid-drive a car is usually LOCKED, which used to read as "Already locked" and silently skip the lock (issue #15,
        // on EVs, where engine is false while driving so that skip was the only one hit).
        val fromTheDrive = departedAtMillis != null && reportedAt != null && reportedAt < departedAtMillis &&
            (status.engine == true || status.isDriving)
        return when {
            // The cached status can predate the drive's end (issue #15), so a pre-departure report can't hold the lock back.
            departedAtMillis != null && !isCurrent(status, departedAtMillis) -> LockDecision.Lock
            status.doorLock == true && !fromTheDrive -> LockDecision.Skip("Already locked")
            status.engine == true -> LockDecision.Skip("Engine running")
            status.isDriving -> LockDecision.Skip("Car is moving")
            else -> LockDecision.Lock
        }
    }

    /** How long before the Bluetooth disconnect a report can be and still describe the parked car: it reports at key-off. */
    const val REPORT_SLACK_MS = 10 * 60 * 1000L

    /** Whether [status] was reported at or after the departure (less [REPORT_SLACK_MS]). A report with no readable time is not. */
    fun isCurrent(status: VehicleStatus, departedAtMillis: Long): Boolean {
        val at = status.reportedAtMillis() ?: return false
        return at >= departedAtMillis - REPORT_SLACK_MS
    }

    /** The same rule over the watch's snapshots: the cars an auto lock would lock, in order. */
    fun targets(vehicles: List<VehicleSnapshot>): List<String> =
        vehicles.filter { it.locked != true && it.engineOn != true && !it.isDriving }.map { it.vin }
}

/** Walk-away lock retries: up to three attempts, 2.5 s then 5 s apart; none when [CarCommandResult.refused] or the daily limit is hit. */
object LockRetry {
    const val MAX_ATTEMPTS = 3

    /** The wait before the next attempt after attempt number [attempt] (1-based) ended with [result], or null to stop. */
    fun nextDelayMs(result: CarCommandResult?, attempt: Int): Long? = when {
        result?.ok == true -> null
        result?.refused == true -> null
        isLimit(result?.message) -> null
        attempt >= MAX_ATTEMPTS -> null
        attempt == 1 -> 2_500L
        else -> 5_000L
    }

    /** The server's "daily ... limit" wording (see AutoLockController.notifyLockFailed). */
    fun isLimit(message: String?): Boolean = message?.contains("limit", ignoreCase = true) == true

    /** Runs [attempt] under this policy, returning the last result and attempt count; [stopOnNull] for callers whose null means "handed on". */
    suspend fun run(stopOnNull: Boolean = false, attempt: suspend () -> CarCommandResult?): Pair<CarCommandResult?, Int> {
        var result = attempt()
        var n = 1
        while (!(stopOnNull && result == null)) {
            val wait = nextDelayMs(result, n) ?: break
            delay(wait)
            result = attempt()
            n++
        }
        return result to n
    }
}

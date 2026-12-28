package com.bloo.bluelink.data

import com.bloo.bluelink.autolock.LockPolicy

/**
 * The detailed trail of every lock and unlock, one "LOCK:" prefix so a report can be searched for it: what was asked and by which
 * path, what the app knew about the car, every answer from the server and how long each step took. No location, PIN or token.
 */
object LockLog {
    fun log(message: String) = AppLog.log("LOCK: $message")

    /** What a car status says about locking, with the report's age: a stale "locked" looks exactly like a fresh one without it. */
    fun status(s: VehicleStatus?, now: Long = System.currentTimeMillis()): String {
        if (s == null) return "no status"
        val age = LockPolicy.reportedAtOf(s)?.let { "${(now - it) / 1000}s old" } ?: "of unknown age"
        return "lock=${s.doorLock} engine=${s.engine} acc=${s.acc} driving=${s.isDriving} trunkOpen=${s.trunkOpen} " +
            "hoodOpen=${s.hoodOpen} doors=${s.doorOpen} report=$age"
    }

    fun snapshot(s: VehicleSnapshot?): String =
        if (s == null) "no stored car" else "stored lock=${s.locked} engine=${s.engineOn} driving=${s.isDriving} brand=${s.brand}"

    fun failure(e: Throwable): String =
        "${e.javaClass.simpleName}: ${e.message}" + if ((e as? BlueLinkException)?.carRefused == true) " (car refused)" else ""

    fun isDoorAction(action: String): Boolean =
        action == CarAction.LOCK || action == CarAction.UNLOCK || action == CarAction.TOGGLE_LOCK
}

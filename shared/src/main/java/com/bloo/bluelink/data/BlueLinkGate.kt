package com.bloo.bluelink.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.bloo.bluelink.suspendRunCatching

/** Process-wide serialization for vehicle-status calls. */
object BlueLinkGate {
    // Callers `withLock` around every vehicle call, so at most one is in flight per process.
    val statusMutex = Mutex()
}

/** A background status read under the account lock, without waking the car; null on failure. */
suspend fun VehicleRepository.lastKnownStatus(v: Vehicle): VehicleStatus? =
    suspendRunCatching { BlueLinkGate.statusMutex.withLock { status(v, refresh = false) } }.getOrNull()

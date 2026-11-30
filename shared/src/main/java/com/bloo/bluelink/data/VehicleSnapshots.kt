package com.bloo.bluelink.data

/**
 * An account vehicle as a minimal [VehicleSnapshot], for background callers with no UI state (unlike `ui/Snapshots.kt`'s
 * `snapshotOf`). [hasBattery] defaults to [Vehicle.isEv].
 */
fun Vehicle.toSnapshot(hasBattery: Boolean = isEv): VehicleSnapshot = VehicleSnapshot(
    vin = vin,
    name = name,
    model = model,
    isEv = isEv,
    hasBattery = hasBattery,
    regId = regId,
    generation = generation,
    brandIndicator = brandIndicator,
)

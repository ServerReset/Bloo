package com.bloo.bluelink.data

/**
 * Whether the car's own state shows [action] has taken effect: true, false while it does not (yet), or null when the action has no
 * state to read back, so it cannot be confirmed at all. A car's acceptance of a command is not the car doing it: the watch waits for this.
 */
fun commandShowsDone(action: String, before: VehicleSnapshot?, now: VehicleSnapshot?): Boolean? {
    val stateful = when (action) {
        CarAction.LOCK, CarAction.UNLOCK, CarAction.TOGGLE_LOCK,
        CarAction.CLIMATE_ON, CarAction.CLIMATE_OFF, CarAction.TOGGLE_CLIMATE,
        CarAction.CHARGE_ON, CarAction.CHARGE_OFF, CarAction.TOGGLE_CHARGE -> true
        else -> false
    }
    if (!stateful) return null
    // Nothing read back yet is not yet shown: keep waiting, never a success.
    if (now == null) return false
    return when (action) {
        CarAction.LOCK -> now.locked == true
        CarAction.UNLOCK -> now.locked == false
        CarAction.TOGGLE_LOCK -> before?.locked != null && now.locked != before.locked
        CarAction.CLIMATE_ON -> now.climateOn == true
        CarAction.CLIMATE_OFF -> now.climateOn == false
        CarAction.TOGGLE_CLIMATE -> before?.climateOn != null && now.climateOn != before.climateOn
        CarAction.CHARGE_ON -> now.charging == true
        CarAction.CHARGE_OFF -> now.charging == false
        CarAction.TOGGLE_CHARGE -> before?.charging != null && now.charging != before.charging
        else -> false
    }
}

package com.bloo.bluelink.wear

import com.bloo.bluelink.data.WatchNotifyPrefs

import com.bloo.bluelink.data.VehicleSnapshot

/** What the watch should do about one car after its state changed. */
internal data class WearAlertPlan(
    /** Show (or keep) the ongoing "charging" card; false means make sure it is gone. */
    val chargingCard: Boolean,
    val chargeComplete: Boolean,
    val lowBattery: Boolean,
)

internal const val WEAR_LOW_PERCENT = 20
internal const val WEAR_FULL_PERCENT = 95

/**
 * The watch's notification rules as one pure, testable decision: the charging card while charging (if wanted);
 * "charged" once on the step out of charging at [WEAR_FULL_PERCENT]; "low battery" once on the step below
 * [WEAR_LOW_PERCENT] when not charging; nothing but the card for a car seen first ([before] null).
 */
internal fun planWearAlerts(
    before: VehicleSnapshot?,
    now: VehicleSnapshot,
    prefs: WatchNotifyPrefs,
): WearAlertPlan {
    val pct = now.percent
    val card = now.charging == true && prefs.charging
    if (before == null) return WearAlertPlan(card, chargeComplete = false, lowBattery = false)
    // "Charged" means it reached the car's own limit (within a point, as on the phone), or near full with no limit,
    // so a car set to stop at 80% is still told its charge is done.
    val fullAt = now.chargeLimitPct?.takeIf { it in 50..100 }?.minus(1) ?: WEAR_FULL_PERCENT
    val complete = prefs.chargeComplete && before.charging == true && now.charging != true &&
        pct != null && pct >= fullAt
    val was = before.percent
    val low = prefs.lowBattery && was != null && pct != null &&
        was >= WEAR_LOW_PERCENT && pct < WEAR_LOW_PERCENT && now.charging != true
    return WearAlertPlan(card, complete, low)
}

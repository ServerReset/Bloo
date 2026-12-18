package com.bloo.bluelink.data

import android.Manifest
import android.content.Context
import android.os.Build
import com.bloo.bluelink.autolock.ActivityRecognitionManager
import com.bloo.bluelink.autolock.AutoLockController
import com.bloo.bluelink.wear.WatchPresence

/**
 * The app's own state, as a report reads it: what is on, what is blocked, and what each car is.
 * Never a VIN, a car name or a location -- a brand, a powertrain, a head unit and a seat capability
 * are not private, and they are what makes a field report answerable.
 */
internal data class ReportState(
    val notifications: Boolean,
    val bluetooth: Boolean,
    val activity: Boolean,
    val backgroundUnrestricted: Boolean,
    val watchAppInstalled: Boolean,
    val autoLockOn: Int,
    val carsKnown: Int,
    /** Distinct non-idle AutoLock detections, e.g. "LOCKED". */
    val autoLockLast: List<String>,
    val cars: List<CarState>,
)

internal data class CarState(val brand: String, val ev: Boolean, val gen5w: Boolean, val seats: SeatCapability?)

/** The report's State section: plain lines, pinned by test. */
internal fun formatReportState(s: ReportState): String = buildString {
    fun yn(b: Boolean) = if (b) "yes" else "no"
    appendLine(
        "Permissions: notifications=${yn(s.notifications)}, bluetooth=${yn(s.bluetooth)}, " +
            "activity recognition=${yn(s.activity)}, background=${if (s.backgroundUnrestricted) "unrestricted" else "restricted"}",
    )
    appendLine("Watch: app installed=${yn(s.watchAppInstalled)}")
    appendLine(
        "AutoLock: on for ${s.autoLockOn} of ${s.carsKnown} car(s)" +
            (if (s.autoLockLast.isEmpty()) "" else "; last ${s.autoLockLast.joinToString()}"),
    )
    if (s.cars.isEmpty()) {
        append("Cars: none")
    } else {
        appendLine("Cars:")
        s.cars.forEach { c ->
            appendLine("  ${c.brand} ${if (c.ev) "EV" else "GAS"} ${if (c.gen5w) "Gen5W" else "ccNC"}: ${seatCapabilityWords(c.seats)}")
        }
    }
}

/** One car's seat capability in a few words, or that the account says nothing about it. */
internal fun seatCapabilityWords(c: SeatCapability?): String {
    if (c == null) return "seats not reported"
    fun heatCool(heat: Boolean, cool: Boolean) = when {
        heat && cool -> "heat+cool"
        heat -> "heat"
        cool -> "cool"
        else -> "none"
    }
    val words = buildList {
        if (c.driverHeat || c.driverCool) add("front " + heatCool(c.driverHeat, c.driverCool))
        if (c.rearLeftHeat || c.rearLeftCool || c.rearRightHeat || c.rearRightCool) {
            add("rear " + heatCool(c.rearLeftHeat || c.rearRightHeat, c.rearLeftCool || c.rearRightCool))
        }
        if (c.wheel) add("wheel")
    }
    return if (words.isEmpty()) "no seat features" else words.joinToString(", ")
}

/** Reads the facts [formatReportState] prints from the app's own stores. */
@Suppress("InlinedApi") // hasPermission checks SDK_INT before touching the API 31 permission; the constant is an inlined string.
internal suspend fun collectReportState(context: Context): ReportState {
    val app = context.applicationContext
    val prefs = SettingsSnapshot.read(app)
    val store = SettingsStore(app)
    val vehicles = runCatching { SnapshotStore(app).current().vehicles }.getOrDefault(emptyList())
    val headUnits = vehicles.mapNotNull { v -> store.headUnit(v.vin, prefs)?.let { v.vin to it } }.toMap()
    val autoLockStates = AutoLockController.state.value.values.map { it.detection }
    return ReportState(
        notifications = Notifications.hasPermission(app),
        bluetooth = app.hasPermission(Manifest.permission.BLUETOOTH_CONNECT, Build.VERSION_CODES.S),
        activity = ActivityRecognitionManager.hasPermission(app),
        backgroundUnrestricted = runCatching { LiveCharge.isBackgroundUnrestricted(app) }.getOrDefault(true),
        watchAppInstalled = WatchPresence.appInstalled(app),
        autoLockOn = vehicles.count { v -> runCatching { store.autoLockConfig(v.vin, prefs).enabled }.getOrDefault(false) },
        carsKnown = vehicles.size,
        // Never IDLE: that is "nothing ever ran", which the absence of a line already says.
        autoLockLast = autoLockStates.map { it.name }.filter { it != "IDLE" }.distinct().sorted(),
        cars = vehicles.map { snap ->
            val v = snap.toVehicle()
            CarState(brand = v.brand.label, ev = v.isEv, gen5w = isGen5WFor(v, headUnits), seats = v.seatCapability)
        },
    )
}

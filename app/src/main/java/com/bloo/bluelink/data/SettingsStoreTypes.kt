package com.bloo.bluelink.data

import com.bloo.bluelink.data.Screen

import android.content.Context
import kotlinx.coroutines.sync.Mutex

// A corrupt settings file resets to empty prefs instead of throwing from every read and crashing launch.
internal val Context.settingsDataStore by safePreferencesDataStore("bloo_settings")

// Module scope, not per instance: SettingsStore is created per call site, so only a process-wide lock serializes syncs.
internal val mainToMainSyncMutex = Mutex()

// Caps each Drive I/O step so a stalled provider can't hold mainToMainSyncMutex forever.
internal const val DRIVE_IO_TIMEOUT_MS = 20_000L

/**
 * Which seat heat/cool functions a car has (user-configured). The US climate command addresses
 * only four seats, even on a 7-seater.
 */
data class SeatConfig(
    val driverHeat: Boolean = true,
    val driverCool: Boolean = false,
    val passHeat: Boolean = true,
    val passCool: Boolean = false,
    val rearLeftHeat: Boolean = false,
    val rearLeftCool: Boolean = false,
    val rearRightHeat: Boolean = false,
    val rearRightCool: Boolean = false,
    /** Whether the car has a heated steering wheel (no reliable API flag). */
    val steeringWheel: Boolean = false,
) {
    val any: Boolean
        get() = driverHeat || driverCool || passHeat || passCool ||
            rearLeftHeat || rearLeftCool || rearRightHeat || rearRightCool
}

/** User-confirmed powertrain (the US API only exposes EV vs gas). */
enum class Powertrain { GAS, HYBRID, PHEV, EV }

/**
 * The ONE powertrain rule for every surface: the user's per-VIN override wins, else infer from
 * [Vehicle.isEv] (EV vs. everything else).
 */
fun resolvePowertrain(v: Vehicle, override: Powertrain?): Powertrain =

    override ?: if (v.isEv) Powertrain.EV else Powertrain.GAS

/**
 * User-confirmed head-unit generation (GEN5W/ccNC) for a Hyundai/Genesis US car, overriding
 * [com.bloo.bluelink.data.isGen5W]'s inference; other regions resolve to a fixed answer.
 */
enum class VehiclePlatform { GEN5W, CCNC }

/** When the biometric app-lock re-engages after the app leaves the foreground. */
enum class LockTiming(val label: String) {
    /** Never re-lock after launch. */
    OFF("Off"),

    /** Re-lock only when the screen turns off while the app is away. */
    SCREEN_OFF("Screen off"),

    /** Re-lock the moment the app is backgrounded, however briefly. */
    IMMEDIATE("Immediate"),
}

/**
 * The key [shouldRelockAfter] switches on (not the persistence format, which is `.name`). No `else`
 * on purpose: a new LockTiming must fail to compile here.
 */
val LockTiming.wireKey: String
    get() = when (this) {
        LockTiming.OFF -> "off"
        LockTiming.SCREEN_OFF -> "screen_off"
        LockTiming.IMMEDIATE -> "immediate"
    }

/** Reorderable detail sections (pebbles), in their default order. */
// "climate" ahead of "ai": pre-conditioning is the most common glance-and-go action.
val DEFAULT_SECTIONS = listOf("summary", "update", "controls", "charge", "climate", "ai", "info", "location", "trips", "diagnostics")

/**
 * Collapse key for the hero card's photo, riding the per-car collapsed-sections set. Not in
 * [DEFAULT_SECTIONS], so it never appears in the pebble-order UI.
 */
const val HERO_PHOTO_SECTION = "hero"

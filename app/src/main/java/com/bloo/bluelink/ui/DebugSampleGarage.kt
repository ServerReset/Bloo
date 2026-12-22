package com.bloo.bluelink.ui

import androidx.core.content.edit
import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.Screen

import android.content.Context
import com.bloo.bluelink.BuildConfig
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.privatePrefs
import com.bloo.bluelink.data.setThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.bloo.bluelink.data.Battery12V
import com.bloo.bluelink.data.Dte
import com.bloo.bluelink.data.EvStatus
import com.bloo.bluelink.data.GeoLocation
import com.bloo.bluelink.data.TempValue
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.EvTrip
import com.bloo.bluelink.data.TripMeasure

/**
 * A sample garage, for store screenshots only. The real garage needs a saved login, and signing in would put a real
 * car and location on a public listing, so this fabricates the state: one car with no real VIN and **no location**.
 * The UI is real; only the data is invented.
 *
 * Behind `BuildConfig.DEBUG`, with the flag written only by the debug receiver, so release reads `false` at the one
 * call site (`coldStartAutoLogin`) and R8 removes the whole object.
 *
 * Commands (debug build only):
 *   adb shell am broadcast -n com.bloo.bluelink/.DebugFixturesReceiver --es cmd garage
 *   adb shell am broadcast -n com.bloo.bluelink/.DebugFixturesReceiver --es cmd lock
 *   adb shell am broadcast -n com.bloo.bluelink/.DebugFixturesReceiver --es cmd off
 */
internal object DebugSampleGarage {
    /** Debug captures only: asks the garage to open its map, as the Location card's Expand does (the captures cannot find the button reliably). */
    val openMapRequests = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Scrolls the current car's page to its Location card (the screenshot run, `--es cmd showmap`). */
    val showMapRequests = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Debug captures only: toggles a car between sharing the width and full screen, as its hero's full-screen button does. */
    val fullScreenRequests = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private const val PREFS = "bloo_debug_fixtures"
    private const val KEY_GARAGE = "sample_garage"
    private const val KEY_LOCK = "sample_lock"
    private const val KEY_FULL = "sample_full"

    /** The car's synthetic identity. Deliberately not a valid VIN, and never displayed. */
    const val SAMPLE_VIN = "SAMPLEVIN00000001"

    fun enabled(context: Context): Boolean =
        (BuildConfig.DEBUG || BuildConfig.BENCHMARK) && prefs(context).getBoolean(KEY_GARAGE, false)

    /** Whether the fabricated state should also come up locked, for the lock-screen capture. */
    fun locked(context: Context): Boolean =
        (BuildConfig.DEBUG || BuildConfig.BENCHMARK) && prefs(context).getBoolean(KEY_LOCK, false)

    /**
     * Whether to use the fuller sample for checking the app's look and motion: a second car and both placed at a public
     * landmark so the map draws. Off for store captures, which must show no location.
     */
    fun full(context: Context): Boolean =
        (BuildConfig.DEBUG || BuildConfig.BENCHMARK) && prefs(context).getBoolean(KEY_FULL, false)

    fun set(context: Context, garage: Boolean?, lock: Boolean?, full: Boolean? = null) {
        if (!BuildConfig.DEBUG && !BuildConfig.BENCHMARK) return
        prefs(context).edit {
            garage?.let { putBoolean(KEY_GARAGE, it) }
            lock?.let { putBoolean(KEY_LOCK, it) }
            full?.let { putBoolean(KEY_FULL, it) }
        }
        if (garage == true) {
            // Mirror the garage load's snapshot publish, so snapshot-only surfaces (widget, QS
            // tile) see the sample cars too instead of an empty store.
            val appContext = context.applicationContext
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                runCatching {
                    val fabricated = apply(UiState(), lock == true, full == true)
                    com.bloo.bluelink.data.SnapshotStore(appContext).saveVehiclesKeepingStatus(
                        fabricated.vehicles.map {
                            snapshotOf(it, fabricated.statuses[it.vin], fabricated, location = fabricated.locations[it.vin])
                        },
                    )
                }
            }
        }
    }

    private fun prefs(context: Context) = context.privatePrefs(PREFS)


    /** Sets the app's own display mode: its stored theme is explicit, so the system night mode does not change captures. */
    fun setTheme(context: Context, theme: String) {
        if (!BuildConfig.DEBUG && !BuildConfig.BENCHMARK) return
        val mode = when (theme.lowercase()) {
            "light" -> ThemeMode.LIGHT
            "dark" -> ThemeMode.DARK
            "system" -> ThemeMode.SYSTEM
            else -> null
        } ?: return
        // The setter is suspend and a receiver is not; a throwaway scope suffices for "write a pref, then restart".
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                SettingsStore(context.applicationContext).setThemeMode(mode)
                AppLog.log("DebugSampleGarage: theme set to $mode")
            }
        }
    }

    /** The fabricated state. No `locations` or `placeNames`, keeping the car's position out of the screenshot. */
    fun apply(state: UiState, locked: Boolean, full: Boolean = false): UiState {
        val car = Vehicle(
            vin = SAMPLE_VIN, regId = "sample-vehicle", name = "My Car", model = "IONIQ 5", generation = "1",
            brandIndicator = "H", isEv = true, odometer = "12,480 mi",
        )
        val status = VehicleStatus(
            doorLock = true,
            airCtrlOn = false,
            engine = false,
            acc = false,
            trunkOpen = false,
            hoodOpen = false,
            defrost = false,
            dte = Dte(value = 214.0, unit = 1),
            airTemp = TempValue(value = "21", unit = 0),
            battery = Battery12V(batSoc = 88, batState = 0),
            evStatus = EvStatus(batteryCharge = false, batteryStatus = 72, batteryPlugin = 0))
        if (full) return fuller(state, locked, car, status)
        return state.copy(
            screen = Screen.Garage,
            vehicles = listOf(car),
            statuses = mapOf(car.vin to status),
            locked = locked,
            loading = false,
            garageLoadError = null,
        )
    }

    /**
     * The fuller sample: a second, charging car, both parked at public landmarks (CN Tower, Toronto City Hall) so the
     * garage swipes and the map draws. Never for a listing.
     */
    private fun fuller(state: UiState, locked: Boolean, car: Vehicle, status: VehicleStatus): UiState {
        val second = Vehicle(
            vin = "SAMPLEVIN00000002", regId = "sample-vehicle-2", name = "Weekend Car", model = "KONA Electric", generation = "1",
            brandIndicator = "H", isEv = true, odometer = "3,210 mi",
        )
        val secondStatus = status.copy(
            doorLock = false,
            dte = Dte(value = 118.0, unit = 1),
            evStatus = EvStatus(batteryCharge = true, batteryStatus = 45, batteryPlugin = 1),
        )
        // A ccNC car (generation 3): the Gen5W gate hides Trips on the two cars above; this one shows it.
        val third = Vehicle(
            vin = "SAMPLEVIN00000003", regId = "sample-vehicle-3", name = "Roadtrip Car", model = "IONIQ 9", generation = "3",
            brandIndicator = "H", isEv = true, odometer = "8,204 mi",
        )
        val thirdStatus = status.copy(
            dte = Dte(value = 301.0, unit = 1),
            evStatus = EvStatus(batteryCharge = true, batteryStatus = 64, batteryPlugin = 1),
        )
        // Sample trips for the ccNC car, so its Trips pebble renders populated in captures.
        val thirdTrips = listOf(
            EvTrip(
                startdate = "2026-12-21 08:15:00", distance = 18.4,
                totalused = 620.0, regen = 130.0,
                mileagetime = TripMeasure(2100.0), duration = TripMeasure(2400.0),
                avgspeed = TripMeasure(31.0), maxspeed = TripMeasure(52.0),
            ),
            EvTrip(
                startdate = "2026-12-20 17:40:00", distance = 6.2,
                totalused = 210.0, regen = 80.0,
                mileagetime = TripMeasure(780.0), duration = TripMeasure(900.0),
                avgspeed = TripMeasure(28.0), maxspeed = TripMeasure(44.0),
            ),
            EvTrip(
                startdate = "2026-12-19 12:05:00", distance = 42.7,
                totalused = 1450.0, regen = 210.0,
                mileagetime = TripMeasure(3300.0), duration = TripMeasure(3600.0),
                avgspeed = TripMeasure(47.0), maxspeed = TripMeasure(71.0),
            ),
        )
        val now = System.currentTimeMillis()
        return state.copy(
            screen = Screen.Garage,
            trips = mapOf(third.vin to thirdTrips),
            vehicles = listOf(car, second, third),
            statuses = mapOf(car.vin to status, second.vin to secondStatus, third.vin to thirdStatus),
            locations = mapOf(car.vin to GeoLocation(43.6426, -79.3871), second.vin to GeoLocation(43.6534, -79.3841), third.vin to GeoLocation(43.6710, -79.3800)),
            locked = locked,
            loading = false,
            garageLoadError = null,
        )
    }
}

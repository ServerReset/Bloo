package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.GeoLocation
import com.bloo.bluelink.data.Vehicle
import kotlinx.coroutines.flow.update
import com.bloo.bluelink.autolock.LocationHelper
import com.bloo.bluelink.data.GeocodedPlace
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.wear.PhoneWatchSyncService
import kotlinx.coroutines.launch

// --- Device location, reverse geocoding, and weather place --

/** Refreshes [UiState.deviceLocation], the phone's last-known position. Fails soft without permission or a fix. */
internal fun AppViewModel.refreshDeviceLocation() {
    viewModelScope.launch {
        val loc = LocationHelper.currentLocation(getApplication()) ?: return@launch
        _deviceLocation.value = loc.toDeviceGeoLocation()
        // Best-effort place name for the "your location" block; a failure keeps the prior name and is never an error.
        reverseGeocode(loc.toDeviceGeoLocation())?.let { place ->
            _state.update { it.copy(devicePlace = place.full) }
        }
        // The same fix feeds weather-follows-device, so the map dot, home weather and distance-to-car agree on "here".
        weather.refreshDeviceLocationForWeather(loc)
        // And the device-position weather for the pebble's "where you are" half.
        weather.loadPhoneWeather()
    }
}

/** A lat/lon as a short place name, or null; geocoding fails routinely and is not an error. */
internal suspend fun AppViewModel.reverseGeocode(loc: GeoLocation): GeocodedPlace? =
    com.bloo.bluelink.data.reverseGeocode(getApplication(), loc.latitude, loc.longitude)

/**
 * Reverse-geocodes [loc] and stores the place for [v]; false on failure. The one place both callers (Locate, a status
 * with GPS) apply a place, so they cannot drift.
 */
internal suspend fun AppViewModel.applyPlace(v: Vehicle, loc: GeoLocation): Boolean {
    val place = reverseGeocode(loc) ?: return false
    // Set outside any update lambda: MutableStateFlow.update may retry its block, so a side
    // effect in there can run twice.
    _placeNames.value = _placeNames.value.withCar(v.vin, place.full)
    _placeZips.value = _placeZips.value.withCar(v.vin, place.compact)
    // The watch shows the same short name, so the car's snapshot keeps it and the watch is sent the change.
    val app = getApplication<android.app.Application>()
    val store = SnapshotStore(app)
    store.current().vehicles.firstOrNull { it.vin == v.vin }?.let { store.updateVehicle(it.copy(place = place.compact)) }
    PhoneWatchSyncService.pushNow(app)
    return true
}

/**
 * Kept in sync by GarageScreen's `LaunchedEffect(expandedMap.vin)` (see [UiState.mapExpanded]).
 * Guarded like [setOnSettingsPageSlot] so panning/zooming the map never re-emits.
 */
fun AppViewModel.setMapExpanded(value: Boolean) {
    if (_state.value.mapExpanded != value) _state.update { it.copy(mapExpanded = value) }
}

fun AppViewModel.setWeatherPlace(query: String) = weather.setWeatherPlace(query)

fun AppViewModel.useDeviceLocationForWeather() = weather.useDeviceLocationForWeather()

/** A device fix as a [GeoLocation]; shared with the live-tracking collector so both agree on speed. */
internal fun android.location.Location.toDeviceGeoLocation(): GeoLocation =
    GeoLocation(latitude, longitude, if (hasSpeed()) speed.toDouble() else null)

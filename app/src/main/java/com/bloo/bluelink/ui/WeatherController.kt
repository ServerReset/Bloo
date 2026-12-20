package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

/**
 * Owns the weather logic: home/car/device fetches via [WeatherApi], the TTL cache guard
 * ([WEATHER_TTL_MS]), and weather-location persistence in [SettingsStore]. [AppViewModel] keeps
 * thin forwarders.
 */

import android.app.Application
import android.location.Geocoder
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.Weather
import com.bloo.bluelink.data.WeatherApi
import com.bloo.bluelink.data.setWeatherFromDeviceLocation
import com.bloo.bluelink.data.setWeatherLocation
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.bloo.bluelink.data.GeoLocation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.bloo.bluelink.data.withinWindow
import kotlinx.coroutines.withContext

/** The three weather places, kept together now that they own their own flow (see AppViewModel.weather). */
internal data class WeatherSlices(
    val home: Weather? = null,
    val car: Map<String, Weather> = emptyMap(),
    val phone: Weather? = null,
)

internal class WeatherController(
    private val app: Application,
    private val settingsStore: SettingsStore,
    private val state: MutableStateFlow<UiState>,
    /** Home, per-car and phone weather, split out of UiState. */
    private val weather: MutableStateFlow<WeatherSlices>,
    private val scope: CoroutineScope,
    /** The phone's live position, split out of UiState (see AppViewModel.deviceLocation). */
    private val deviceLocation: kotlinx.coroutines.flow.StateFlow<com.bloo.bluelink.data.GeoLocation?>,
    /** The toast line, split out of UiState (see AppViewModel.message). */
    private val message: MutableStateFlow<UiMessage?>,
    /** Per-VIN car positions, split out of UiState (see AppViewModel.locations). */
    private val locations: StateFlow<Map<String, GeoLocation>>,
) {
    /**
     * Clears the "home" weather location (lat/lon/label) and any fetched reading so the pebble
     * hides.
     */
    fun clearWeatherLocation() = scope.launch {
        settingsStore.setWeatherLocation(null, null, null)
        weather.update { cur -> cur.copy(home = null) }
    }

    /** Forward-geocode a place name and save it as the weather location. */
    fun setWeatherPlace(query: String) = scope.launch {
        val q = query.trim()
        if (q.isBlank()) return@launch
        // @Suppress("DEPRECATION"): see SettingsStore's identical note -- the sync Geocoder form is
        // the only one that exists below API 33, where this app still runs; the async listener
        // overload would need an API-level branch.
        @Suppress("DEPRECATION")
        val hit = withContext(Dispatchers.IO) {
            runCatching {
                Geocoder(app, Locale.getDefault()).getFromLocationName(q, 1)?.firstOrNull()
            }.getOrNull()
        }
        if (hit == null) {
            message.value = UiMessage(com.bloo.bluelink.data.notificationStringsPref(app, settingsStore).noMatchesTpl.replace("%1\$s", q))
            return@launch
        }
        val label = listOfNotNull(hit.locality ?: hit.subAdminArea, hit.adminArea)
            .distinct().joinToString(", ").ifBlank { q }
        settingsStore.setWeatherLocation(hit.latitude, hit.longitude, label)
        loadHomeWeather(force = true)
    }

    /** Use the device's last-known location as the weather location (needs permission). */
    fun useDeviceLocationForWeather() = scope.launch {
        val ok = withContext(Dispatchers.IO) { settingsStore.setWeatherFromDeviceLocation() }
        if (!ok) {
            message.value = UiMessage(com.bloo.bluelink.data.notificationStringsPref(app, settingsStore).noDeviceLocation)
            return@launch
        }
        loadHomeWeather(force = true)
    }

    /**
     * Silently re-syncs the weather location to the device's current position, only when
     * [SettingsStore.Appearance.weatherFollowsDevice] is set.
     */
    fun refreshDeviceLocationForWeather(preloaded: android.location.Location? = null) = scope.launch {
        if (!settingsStore.appearance.first().weatherFollowsDevice) return@launch
        if (withContext(Dispatchers.IO) { settingsStore.setWeatherFromDeviceLocation(preloaded) }) loadHomeWeather(force = true)
    }

    /** Fetch weather for the configured home location. Skips if a recent reading exists. */
    fun loadHomeWeather(force: Boolean = false) = scope.launch {
        val appearance = settingsStore.appearance.first()
        val lat = appearance.weatherLat
        val lon = appearance.weatherLon
        if (lat == null || lon == null) {
            weather.update { cur -> cur.copy(home = null) }
            return@launch
        }
        val cached = state.value.homeWeather
        if (isFresh(cached?.fetchedAt, force)) return@launch
        WeatherApi.fetch(lat, lon)?.let { w -> weather.value = weather.value.copy(home = w) }
    }

    /** True when a reading fetched at [fetchedAt] is still within the weather TTL and nobody asked for a [force]d refresh. */
    private fun isFresh(fetchedAt: Long?, force: Boolean): Boolean =
        !force && fetchedAt != null && withinWindow(System.currentTimeMillis(), fetchedAt, WEATHER_TTL_MS)

    /** Fetch weather at a car's last-known location, if any. */
    fun loadCarWeather(v: Vehicle, force: Boolean = false) = scope.launch {
        val loc = locations.value[v.vin] ?: return@launch
        val cached = state.value.carWeather[v.vin]
        // Same guard as loadHomeWeather above.
        if (isFresh(cached?.fetchedAt, force)) return@launch
        WeatherApi.fetch(loc.latitude, loc.longitude)?.let { w ->
            weather.update { cur -> cur.copy(car = cur.car.withCar(v.vin, w)) }
        }
    }

    /**
     * Fetch weather at the phone's own last-known position ([UiState.deviceLocation]) for the
     * "here" reading. Called from [AppViewModel.refreshDeviceLocation]; fails soft (keeps the prior
     * reading) on no fix.
     */
    fun loadPhoneWeather(force: Boolean = false) = scope.launch {
        val loc = deviceLocation.value ?: return@launch
        val cached = state.value.phoneWeather
        if (isFresh(cached?.fetchedAt, force)) return@launch
        WeatherApi.fetch(loc.latitude, loc.longitude)?.let { w ->
            weather.update { cur -> cur.copy(phone = w) }
        }
    }
}

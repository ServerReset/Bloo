package com.bloo.bluelink.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.bloo.bluelink.ui.ColorPalette
import com.bloo.bluelink.ui.CustomPaletteData
import kotlinx.coroutines.flow.first
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import com.bloo.uicommon.content
import com.bloo.bluelink.suspendRunCatching

suspend fun SettingsStore.setColorPalette(palette: ColorPalette) {
    editTracked { it[SettingsStore.Keys.PALETTE] = palette.name }
}

/**
 * The [json] instance is passed in (climateJson vs paletteJson, both ignoreUnknownKeys=true but
 * kept explicit per section) rather than hardcoded here.
 */
internal fun <T> SettingsStore.decodeJsonOr(json: Json, serializer: DeserializationStrategy<T>, raw: String, default: T): T =

    runCatching { json.decodeFromString(serializer, raw) }.getOrElse { default }

/** Last-used climate settings for a car, restored when the pebble reopens. */
suspend fun SettingsStore.savedClimate(vin: String): ClimateRequest? {
    val raw = SettingsSnapshot.read(context)[stringPreferencesKey("climate_$vin")] ?: return null
    return suspendRunCatching { climateJson.decodeFromString(ClimateRequest.serializer(), raw) }.getOrNull()
}

suspend fun SettingsStore.saveClimate(vin: String, req: ClimateRequest) {
    editTracked {
        it[stringPreferencesKey("climate_$vin")] = climateJson.encodeToString(ClimateRequest.serializer(), req)
    }
}

/** User-named climate presets for a car. */
suspend fun SettingsStore.climatePresets(vin: String): List<ClimatePreset> =

    climatePresets(vin, SettingsSnapshot.read(context))

fun SettingsStore.climatePresets(vin: String, p: Preferences): List<ClimatePreset> {
    val raw = p[stringPreferencesKey("climate_presets_$vin")] ?: return emptyList()
    return decodeJsonOr(climateJson, presetListSerializer, raw, emptyList())
}

/** Insert-or-replace by [ClimatePreset.id]; the whole list is rewritten. */
suspend fun SettingsStore.saveClimatePreset(vin: String, preset: ClimatePreset) {
    val existing = climatePresets(vin).toMutableList()
    val idx = existing.indexOfFirst { it.id == preset.id }
    if (idx >= 0) existing[idx] = preset else existing.add(preset)
    editTracked {
        it[stringPreferencesKey("climate_presets_$vin")] = climateJson.encodeToString(presetListSerializer, existing)
    }
}

suspend fun SettingsStore.deleteClimatePreset(vin: String, id: String) {
    val updated = climatePresets(vin).filter { it.id != id }
    editTracked {
        it[stringPreferencesKey("climate_presets_$vin")] = climateJson.encodeToString(presetListSerializer, updated)
    }
}

/** Persist a full, reordered preset list for a car. */
suspend fun SettingsStore.setClimatePresets(vin: String, presets: List<ClimatePreset>) {
    editTracked {
        it[stringPreferencesKey("climate_presets_$vin")] = climateJson.encodeToString(presetListSerializer, presets)
    }
}

private suspend fun SettingsStore.readCustomPalettes(): List<CustomPaletteData> {
    val raw = SettingsSnapshot.read(context)[SettingsStore.Keys.CUSTOM_PALETTES] ?: return emptyList()
    return decodeJsonOr(paletteJson, paletteListSerializer, raw, emptyList())
}

/** Insert or replace a custom palette by id. */
suspend fun SettingsStore.saveCustomPalette(palette: CustomPaletteData) {
    val updated = readCustomPalettes().filter { it.id != palette.id } + palette
    editTracked {
        it[SettingsStore.Keys.CUSTOM_PALETTES] = paletteJson.encodeToString(paletteListSerializer, updated)
    }
}

/** Remove a custom palette; clears the active id if it matches. */
suspend fun SettingsStore.deleteCustomPalette(id: String) {
    val updated = readCustomPalettes().filter { it.id != id }
    editTracked { prefs ->
        prefs[SettingsStore.Keys.CUSTOM_PALETTES] = paletteJson.encodeToString(paletteListSerializer, updated)
        if (prefs[SettingsStore.Keys.ACTIVE_CUSTOM_PALETTE_ID] == id) prefs.remove(SettingsStore.Keys.ACTIVE_CUSTOM_PALETTE_ID)
    }
}

/** Set which custom palette is active (null = use a built-in palette). */
suspend fun SettingsStore.setActiveCustomPaletteId(id: String?) {
    editTracked {
        if (id == null) it.remove(SettingsStore.Keys.ACTIVE_CUSTOM_PALETTE_ID)
        else it[SettingsStore.Keys.ACTIVE_CUSTOM_PALETTE_ID] = id
    }
}

/** Set or clear the weather location. Passing null lat/lon clears it. */
suspend fun SettingsStore.setWeatherLocation(lat: Double?, lon: Double?, label: String?) {
    editTracked {
        if (lat == null || lon == null) {
            it.remove(SettingsStore.Keys.WEATHER_LAT)
            it.remove(SettingsStore.Keys.WEATHER_LON)
            it.remove(SettingsStore.Keys.WEATHER_LABEL)
        } else {
            it[SettingsStore.Keys.WEATHER_LAT] = lat.toString()
            it[SettingsStore.Keys.WEATHER_LON] = lon.toString()
            if (label.isNullOrBlank()) it.remove(SettingsStore.Keys.WEATHER_LABEL) else it[SettingsStore.Keys.WEATHER_LABEL] = label
        }
        it.remove(SettingsStore.Keys.WEATHER_FOLLOWS_DEVICE)
    }
}

/**
 * Set the home weather location from this device's own last-known GPS fix, reverse-geocoded to a
 * place label -- the phone Settings screen's "My location" action.
 */
// The grant is checked just below (through the app's hasPermission helper, which lint cannot see
// through) and every location call is wrapped, so a mid-call revoke is handled too.
@android.annotation.SuppressLint("MissingPermission")
suspend fun SettingsStore.setWeatherFromDeviceLocation(preloaded: android.location.Location? = null): Boolean {
    val loc = preloaded ?: run {
        // Fail fast without a grant; the runCatching below still covers a mid-call revoke.
        if (!context.hasPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)) return false
        suspendRunCatching {
            val lm = context.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
            listOf(
                android.location.LocationManager.GPS_PROVIDER,
                android.location.LocationManager.NETWORK_PROVIDER,
                android.location.LocationManager.PASSIVE_PROVIDER,
            ).firstNotNullOfOrNull { p -> suspendRunCatching { lm.getLastKnownLocation(p) }.getOrNull() }
        }.getOrNull() ?: return false
    }
    // @Suppress("DEPRECATION"): the sync Geocoder is the only form on every API level from minSdk 26.
    @Suppress("DEPRECATION")
    val label = suspendRunCatching {
        android.location.Geocoder(context, java.util.Locale.getDefault())
            .getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()?.let { a ->
                listOfNotNull(a.locality ?: a.subAdminArea, a.adminArea).distinct()
                    .joinToString(", ")
                    // .ifBlank: an Address with no locality or area joins to "", which `?:` misses.
                    .ifBlank { "My location" }
            }
    }.getOrNull() ?: "My location"
    setWeatherLocation(loc.latitude, loc.longitude, label)
    // Re-set after setWeatherLocation clears it, so later refreshes keep following the device.
    editTracked { it[SettingsStore.Keys.WEATHER_FOLLOWS_DEVICE] = "true" }
    return true
}

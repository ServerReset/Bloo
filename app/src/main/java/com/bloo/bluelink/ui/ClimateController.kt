package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import android.app.Application
import com.bloo.bluelink.data.ClimatePreset
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.deleteClimatePreset
import com.bloo.bluelink.data.saveClimatePreset
import com.bloo.bluelink.data.savedClimate
import com.bloo.bluelink.data.setClimatePresets
import com.bloo.bluelink.data.ClimateSync
import com.bloo.bluelink.data.toClimateSync
import com.bloo.bluelink.wear.PhoneWatchSyncService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The climate slice of the app: the saved draft, the presets and the cross-composition climate mirror. It reads and writes the same
 * [UiState] as [AppViewModel] (no state of its own), so the screens see one truth.
 */
internal class ClimateController(
    private val app: Application,
    private val settingsStore: SettingsStore,
    private val state: MutableStateFlow<UiState>,
    /** Climate mirror per VIN, split out of UiState (see AppViewModel.climateSync). */
    private val climateSync: MutableStateFlow<Map<String, ClimateSync>>,
    /** Saved presets per VIN, split out of UiState (see AppViewModel.climatePresets). */
    private val climatePresets: MutableStateFlow<Map<String, List<ClimatePreset>>>,
    private val scope: CoroutineScope,
    private val saveJobs: MutableMap<String, Job>,
) {
    /** Restore the last-used climate settings for a car (null if never saved). */
    suspend fun loadSavedClimate(v: Vehicle): ClimateRequest? = settingsStore.savedClimate(v.vin)

    /** Debounced cross-composition mirror of the live climate draft. */
    fun saveClimateDebounced(v: Vehicle, req: ClimateRequest, activePresetId: String?) {
        saveJobs[v.vin]?.cancel()
        saveJobs[v.vin] = scope.launch {
            delay(400)
            publishClimateState(v.vin, activePresetId, req)
        }
    }

    // Preset CRUD is optimistic: write UiState.climatePresets at once, then persist to SettingsStore asynchronously.

    /** Saves the draft as a named preset with a timestamp id, so same-named presets never collide. */
    fun saveClimatePreset(v: Vehicle, name: String, req: ClimateRequest) {
        val preset = ClimatePreset(
            id = System.currentTimeMillis().toString(),
            name = name.trim().ifBlank { "Preset" },
            request = req,
        )
        climatePresets.value = climatePresets.value + (v.vin to (climatePresets.value[v.vin].orEmpty() + preset))
        scope.launch {
            settingsStore.saveClimatePreset(v.vin, preset)
            // The watch offers the same presets.
            PhoneWatchSyncService.pushNow(app)
        }
    }

    /** Save one preset's name and what it sets (the same save, under its own id). */
    fun updateClimatePreset(v: Vehicle, id: String, name: String, req: ClimateRequest) {
        val current = climatePresets.value[v.vin].orEmpty().firstOrNull { it.id == id } ?: return
        val updated = current.copy(name = name.trim().ifBlank { current.name }, request = req)
        climatePresets.value = climatePresets.value + (v.vin to climatePresets.value[v.vin].orEmpty().map { p -> if (p.id == id) updated else p })
        scope.launch {
            settingsStore.saveClimatePreset(v.vin, updated)
            PhoneWatchSyncService.pushNow(app)
        }
    }

    /** Remove one saved preset by id. */
    fun deleteClimatePreset(v: Vehicle, id: String) {
        climatePresets.value = climatePresets.value.withCar(v.vin, climatePresets.value[v.vin].orEmpty().filter { p -> p.id != id })
        scope.launch {
            settingsStore.deleteClimatePreset(v.vin, id)
            PhoneWatchSyncService.pushNow(app)
        }
    }

    /** Persist a new drag-and-drop order for a car's saved presets. */
    fun reorderClimatePresets(v: Vehicle, ordered: List<ClimatePreset>) {
        climatePresets.value = climatePresets.value.withCar(v.vin, ordered)
        scope.launch {
            settingsStore.setClimatePresets(v.vin, ordered)
            PhoneWatchSyncService.pushNow(app)
        }
    }

    /** Mirrors this car's climate draft and preset to cross-composition state; skips unchanged writes so it cannot echo-loop. */
    fun publishClimateState(vin: String, presetId: String?, req: ClimateRequest) {
        val cs = req.toClimateSync(presetId)
        if (climateSync.value[vin] == cs) return
        climateSync.value = climateSync.value + (vin to cs)
    }
}

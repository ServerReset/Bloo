package com.bloo.bluelink.ui

import com.bloo.bluelink.data.VehiclePlatform

import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.Powertrain
import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.lastServiceMiles
import com.bloo.bluelink.data.serviceIntervalMiles
import com.bloo.bluelink.data.setHeadUnit
import com.bloo.bluelink.data.setHotspots
import com.bloo.bluelink.data.setImageUrl
import com.bloo.bluelink.data.setLastServiceMiles
import com.bloo.bluelink.data.setLicensePlate
import com.bloo.bluelink.data.setPowertrain
import com.bloo.bluelink.data.setSeatFlag
import com.bloo.bluelink.data.setSectionOrder
import com.bloo.bluelink.data.setServiceIntervalMiles
import com.bloo.bluelink.data.setTextClearPhoto
import com.bloo.bluelink.data.setSurroundRefused
import com.bloo.bluelink.data.setSurroundView
import com.bloo.bluelink.data.SurroundViewAccess
import com.bloo.bluelink.data.learnClimate
import com.bloo.bluelink.data.learnComfort
import com.bloo.bluelink.data.SmartClimateMode
import com.bloo.bluelink.data.ClimateRequest
import kotlinx.coroutines.flow.update
import com.bloo.bluelink.data.comfortLevelsOf
import kotlinx.coroutines.launch

/** This per-car map with [vin]'s entry set to [value], or dropped when [value] is null. */
private fun <V> Map<String, V>.withEntry(vin: String, value: V?): Map<String, V> = if (value == null) this - vin else this + (vin to value)

// --- Per-car identity, service, seats, powertrain and layout settings --

/** Set (or, with a blank string, clear) a custom car photo URL. */
fun AppViewModel.setVehicleImage(vin: String, url: String) {
    _imageUrls.value = _imageUrls.value.withEntry(vin, url.trim().ifBlank { null })
    persist { setImageUrl(vin, url) }
}

fun AppViewModel.setLicensePlate(vin: String, plate: String) {
    _state.update {
        _serviceInfo.value = _serviceInfo.value.copy(plates = _serviceInfo.value.plates.withEntry(vin, plate.trim().ifBlank { null }))
        it
    }
    // Store write immediate (durability), cross-surface publish debounced (see publishDebounced).
    persist { setLicensePlate(vin, plate) }
    publishDebounced("plate:$vin")
}

fun AppViewModel.setLastServiceMiles(vin: String, miles: Int?) {
    _state.update {
        _serviceInfo.value = _serviceInfo.value.copy(lastService = _serviceInfo.value.lastService.withEntry(vin, miles))
        it
    }
    persist { setLastServiceMiles(vin, miles) }
    publishDebounced("lastService:$vin")
}

fun AppViewModel.setServiceIntervalMiles(vin: String, miles: Int?) {
    _state.update {
        _serviceInfo.value = _serviceInfo.value.copy(interval = _serviceInfo.value.interval.withEntry(vin, miles))
        it
    }
    persist { setServiceIntervalMiles(vin, miles) }
    publishDebounced("serviceInterval:$vin")
}

/**
 * Toggles one seat heat/cool or wheel-heat flag. [field] is a short code ("dh"/"dc" driver, "ph"/"pc" passenger,
 * "rlh"/"rlc"/"rrh"/"rrc" rear, "sw" wheel); an unknown code is a no-op.
 */
fun AppViewModel.setSeatFlag(v: Vehicle, field: String, value: Boolean) {
    val current = _seatConfigs.value[v.vin] ?: SeatConfig()
    val updated = when (field) {
        "dh" -> current.copy(driverHeat = value)
        "dc" -> current.copy(driverCool = value)
        "ph" -> current.copy(passHeat = value)
        "pc" -> current.copy(passCool = value)
        "rlh" -> current.copy(rearLeftHeat = value)
        "rlc" -> current.copy(rearLeftCool = value)
        "rrh" -> current.copy(rearRightHeat = value)
        "rrc" -> current.copy(rearRightCool = value)
        "sw" -> current.copy(steeringWheel = value)
        else -> current
    }
    _seatConfigs.value = _seatConfigs.value.withCar(v.vin, updated)
    persist { setSeatFlag(v.vin, field, value) }
}

fun AppViewModel.setPowertrain(v: Vehicle, value: Powertrain) {
    _powertrains.value = _powertrains.value.withCar(v.vin, value)
    viewModelScope.launch { settingsStore.setPowertrain(v.vin, value); persistSnapshots() }
}


fun AppViewModel.setSurroundView(v: Vehicle, value: SurroundViewAccess) {
    _surround.value = _surround.value.copy(access = _surround.value.access.withCar(v.vin, value), refused = _surround.value.refused - v.vin)
    // Choosing again is a fresh try: the refusal from before no longer hides the feature.
    viewModelScope.launch {
        settingsStore.setSurroundView(v.vin, value)
        settingsStore.setSurroundRefused(v.vin, false)
    }
}

/** Records that Bluelink refused this car's surround-view request (or clears it), so the feature is hidden for that car. */
fun AppViewModel.setSurroundRefused(v: Vehicle, refused: Boolean) {
    _surround.value = _surround.value.copy(refused = if (refused) _surround.value.refused + (v.vin to true) else _surround.value.refused - v.vin)
    viewModelScope.launch { settingsStore.setSurroundRefused(v.vin, refused) }
}

/** Pin or unpin a pebble in the dual-column hot spot. */
fun AppViewModel.setHotspot(v: Vehicle, section: String) {
    val current = _hotspotSections.value[v.vin]
    // Toggle: if the section is already in the secondary slot, unpin it; otherwise pin it
    val updated = if (current == section) null else section
    _hotspotSections.value = _hotspotSections.value.withEntry(v.vin, updated)
    persist { setHotspots(v.vin, _hotspotSections.value[v.vin]) }
}

/** Persist a new pebble order for a car (drag-and-drop on the card). */
fun AppViewModel.setSectionOrder(v: Vehicle, order: List<String>) {
    _sectionOrders.value = _sectionOrders.value.withCar(v.vin, order)
    persist { setSectionOrder(v.vin, order) }
}

/** A feel answer (or a plain start, counted as right) moves what smart climate has learned for this car, in synced settings. */
fun AppViewModel.learnClimate(v: Vehicle, ambientF: Int, deltaF: Int) {
    viewModelScope.launch {
        val next = settingsStore.learnClimate(v.vin, ambientF, deltaF)
        _learned.value = _learned.value.copy(climate = _learned.value.climate + (v.vin to next))
    }
}

/** The head unit a person says this car has, where its account cannot tell (Kia, Europe, Canada). */
fun AppViewModel.setHeadUnit(v: Vehicle, value: com.bloo.bluelink.data.VehiclePlatform) {
    _headUnitChoices.value = _headUnitChoices.value.withCar(v.vin, value)
    persist { setHeadUnit(v.vin, value) }
}

/** Whether this car's name and charge sit clear of its photo, rather than over it. */
fun AppViewModel.setTextClearPhoto(v: Vehicle, value: Boolean) {
    _textClearPhotos.value = _textClearPhotos.value.withCar(v.vin, value)
    persist { setTextClearPhoto(v.vin, value) }
}

/**
 * A manual start that differs from the chosen smart comfort moves that day's seat, wheel and defrost levels toward
 * it, kept in synced settings.
 */
fun AppViewModel.learnComfort(v: Vehicle, mode: SmartClimateMode, req: ClimateRequest) {
    viewModelScope.launch {
        val next = settingsStore.learnComfort(v.vin, mode, comfortLevelsOf(req, mode))
        _learned.value = _learned.value.copy(comfort = _learned.value.comfort + (v.vin to next))
    }
}



package com.bloo.bluelink.ui

import com.bloo.bluelink.data.VehiclePlatform
import com.bloo.bluelink.data.surroundViewShown
import com.bloo.bluelink.data.platformFor

import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.Powertrain
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.isGen5W
import com.bloo.bluelink.data.resolvePowertrain

/*
 * The powertrain questions as plain functions, so a composable that holds the powertrain map from
 * its flow can ask them without touching the UiState aggregate (a member call would evaluate
 * `state.value` and subscribe to every emission).
 */

/** The powertrain label, for a caller holding the powertrain map. */
fun powertrainLabelFor(v: Vehicle, powertrains: Map<String, Powertrain>): String = when (resolvePowertrain(v, powertrains[v.vin])) {
    Powertrain.GAS -> "Gas"
    Powertrain.HYBRID -> "Hybrid"
    Powertrain.PHEV -> "PHEV"
    Powertrain.EV -> "EV"
}

/** Whether a surround-view feature shows, for a caller holding the platform and surround maps. */
fun surroundOnFor(
    v: Vehicle,
    hasFeature: Boolean,
    headUnits: Map<String, com.bloo.bluelink.data.VehiclePlatform>,
    surround: SurroundUi,
): Boolean = com.bloo.bluelink.data.surroundViewShown(
    hasFeature, platformFor(v, headUnits), v.trim, surround.access[v.vin], refused = surround.refused[v.vin] == true,
)

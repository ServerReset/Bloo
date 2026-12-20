package com.bloo.bluelink.ui

import com.bloo.bluelink.data.VehiclePlatform
import com.bloo.bluelink.data.surroundViewShown
import com.bloo.bluelink.data.platformFor

import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.Vehicle

/*
 * The powertrain questions as plain functions, so a composable that holds the powertrain map from
 * its flow can ask them without touching the UiState aggregate (a member call would evaluate
 * `state.value` and subscribe to every emission).
 */

/** Whether a surround-view feature shows, for a caller holding the platform and surround maps. */
fun surroundOnFor(
    v: Vehicle,
    hasFeature: Boolean,
    headUnits: Map<String, com.bloo.bluelink.data.VehiclePlatform>,
    surround: SurroundUi,
): Boolean = com.bloo.bluelink.data.surroundViewShown(
    hasFeature, platformFor(v, headUnits), v.trim, surround.access[v.vin], refused = surround.refused[v.vin] == true,
)

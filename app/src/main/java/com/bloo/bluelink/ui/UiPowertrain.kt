package com.bloo.bluelink.ui

import com.bloo.bluelink.data.Powertrain
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.resolvePowertrain

/*
 * The powertrain questions as plain functions, so a composable that holds the powertrain map from
 * its flow can ask them without touching the UiState aggregate (a member call would evaluate
 * `state.value` and subscribe to every emission).
 */

/** True for a car with a drive battery (EV or plug-in hybrid). */
fun batteryOf(v: Vehicle, powertrains: Map<String, Powertrain>): Boolean =
    resolvePowertrain(v, powertrains[v.vin]).let { it == Powertrain.EV || it == Powertrain.PHEV }

/** True for anything that burns fuel (everything except a pure EV). */
fun fuelOf(v: Vehicle, powertrains: Map<String, Powertrain>): Boolean =
    resolvePowertrain(v, powertrains[v.vin]) != Powertrain.EV

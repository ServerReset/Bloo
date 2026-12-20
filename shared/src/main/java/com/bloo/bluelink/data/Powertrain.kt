package com.bloo.bluelink.data

/** User-confirmed powertrain (the US API only exposes EV vs gas). */
enum class Powertrain { GAS, HYBRID, PHEV, EV }

/**
 * The ONE powertrain rule for every surface: the user's per-VIN override wins, else infer from
 * [Vehicle.isEv] (EV vs. everything else).
 */
fun resolvePowertrain(v: Vehicle, override: Powertrain?): Powertrain =
    override ?: if (v.isEv) Powertrain.EV else Powertrain.GAS

/** The powertrain word, for a caller holding the powertrain map. */
fun powertrainLabelFor(v: Vehicle, powertrains: Map<String, Powertrain>): String =
    when (resolvePowertrain(v, powertrains[v.vin])) {
        Powertrain.GAS -> "Gas"
        Powertrain.HYBRID -> "Hybrid"
        Powertrain.PHEV -> "PHEV"
        Powertrain.EV -> "EV"
    }

/** User-confirmed head-unit generation for a Hyundai/Genesis US car. */
enum class VehiclePlatform { GEN5W, CCNC }

/** Effective head-unit generation for a caller holding the choice map. */
fun platformFor(v: Vehicle, choices: Map<String, VehiclePlatform>): VehiclePlatform =
    choices[v.vin] ?: if (v.isGen5W) VehiclePlatform.GEN5W else VehiclePlatform.CCNC

/** [platformFor] collapsed to the yes/no every UI gate asks. */
fun isGen5WFor(v: Vehicle, choices: Map<String, VehiclePlatform>): Boolean =
    platformFor(v, choices) == VehiclePlatform.GEN5W

/** True for a car with a drive battery (EV or plug-in hybrid). */
fun batteryOf(v: Vehicle, powertrains: Map<String, Powertrain>): Boolean =
    resolvePowertrain(v, powertrains[v.vin]).let { it == Powertrain.EV || it == Powertrain.PHEV }

/** True for anything that burns fuel (everything except a pure EV). */
fun fuelOf(v: Vehicle, powertrains: Map<String, Powertrain>): Boolean =
    resolvePowertrain(v, powertrains[v.vin]) != Powertrain.EV

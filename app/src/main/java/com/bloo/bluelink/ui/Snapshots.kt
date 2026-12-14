package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

/**
 * The pure reshapings between the in-memory [UiState] and the persisted / external
 * [VehicleSnapshot] form, kept out of AppViewModel so the mapping is pinnable on the JVM.
 */

import com.bloo.bluelink.data.ComfortModel
import com.bloo.bluelink.data.GeoLocation
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehiclePlatform
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.displayChargeLimit
import com.bloo.bluelink.data.percentFor
import com.bloo.bluelink.data.platformOverridable
import com.bloo.bluelink.data.rangeMiFor
import com.bloo.bluelink.data.ComfortCaps
import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.data.toGeoLocation

    internal fun snapshotOf(
        v: Vehicle, status: VehicleStatus?, state: UiState,
        fetchedAt: Long? = null, location: GeoLocation? = null, seatConfig: SeatConfig? = null,
        comfortModel: ComfortModel? = null, service: ServiceInfo? = null,
    ): VehicleSnapshot {
        // Use the effective powertrain (a PHEV reads battery %, not fuel %).
        val hasBattery = state.hasBattery(v)
        // Write the EFFECTIVE (override-applied) generation, so snapshot-only consumers agree with the user's
        // correction via the same isGen5W check.
        val effectiveGeneration = if (v.platformOverridable) {
            when (state.platformOf(v)) {
                VehiclePlatform.GEN5W -> "2"
                VehiclePlatform.CCNC -> "3"
            }
        } else {
            v.generation
        }
        val percent = status?.percentFor(hasBattery)
        val rangeExact = status?.rangeMiFor(hasBattery)
        val range = rangeExact?.let { kotlin.math.round(it).toInt() }
        // `locate()` prefers the GPS carried by a status refresh, but falls back to
        // `repoFor(v).location(v)` (findMyCar) and stores that in `_state.locations` only -- and
        // Canada's repo has no GPS on its status at all, so that fallback is its ONLY source.
        val fix = status.toGeoLocation() ?: location
        return VehicleSnapshot(
            comfortCaps = comfortCapsOf(seatConfig ?: SeatConfig()).encode(),
            comfortModel = comfortModel?.encode(),
            vin = v.vin,
            name = v.name,
            model = v.model,
            isEv = v.isEv,
            hasBattery = hasBattery,
            regId = v.regId,
            generation = effectiveGeneration,
            brandIndicator = v.brandIndicator,
            percent = percent,
            rangeMi = range,
            rangeMiExact = rangeExact,
            locked = status?.doorLock,
            charging = status?.evStatus?.batteryCharge,
            climateOn = status?.airCtrlOn,
            engineOn = status?.engine,
            lat = fix?.latitude,
            lon = fix?.longitude,
            speedMph = fix?.speed,
            updated = status?.dateTime,
            // When this status was really fetched, not "now", so a save never makes old data look fresh or outrank a newer
            // background status. 0 when there is no status yet.
            fetchedAt = if (status != null) fetchedAt ?: System.currentTimeMillis() else 0L,
            odometer = v.odometer,
            licensePlate = service?.plates?.get(v.vin),
            lastServiceMiles = service?.lastService?.get(v.vin),
            serviceIntervalMiles = service?.interval?.get(v.vin),
            chargeLimitPct = status?.evStatus?.displayChargeLimit(),
            chargeMinutes = status?.evStatus?.takeIf { it.batteryCharge == true }?.minutesToFull?.takeIf { it > 0 },
        )
    }

    internal fun applyOrder(vehicles: List<Vehicle>, order: List<String>): List<Vehicle> {
        if (order.isEmpty()) return vehicles
        val byVin = vehicles.associateBy { it.vin }
        val ordered = order.mapNotNull { byVin[it] }
        val rest = vehicles.filter { it.vin !in order }
        return ordered + rest
    }

    internal fun electric(v: Vehicle, state: UiState) =
        if (state.hasBattery(v)) v.copy(isEv = true) else v

/** The heat and cool a car has, from the person's seat setup, for smart comfort. */
internal fun comfortCapsOf(s: SeatConfig): ComfortCaps = ComfortCaps(
    driverHeat = s.driverHeat,
    driverCool = s.driverCool,
    passHeat = s.passHeat,
    passCool = s.passCool,
    rearLeftHeat = s.rearLeftHeat,
    rearLeftCool = s.rearLeftCool,
    rearRightHeat = s.rearRightHeat,
    rearRightCool = s.rearRightCool,
    wheel = s.steeringWheel,
)

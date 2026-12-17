package com.bloo.bluelink.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Data models for the Hyundai Blue Link US telematics API. */

/** OAuth token response (login and refresh); [refreshToken] is null when a refresh reuses the existing one. */
@Serializable
data class TokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: String? = null,
    @SerialName("token_type") val tokenType: String? = null,
)

// --- Enrollment / vehicle list -------------------------------------------

/** Enrollment/details response: every car on the account. */
@Serializable
data class EnrollmentResponse(
    val enrolledVehicleDetails: List<EnrolledVehicle> = emptyList(),
)

/** The API's wrapper around each vehicle's details; unwrapped by [toVehicle]. */
@Serializable
data class EnrolledVehicle(
    val vehicleDetails: VehicleDetails,
)

@Serializable
data class VehicleDetails(
    val vin: String,
    // Defaulted: non-connected vehicles have no regid, and one failed decode would hide every car.
    val regid: String = "",
    val nickName: String? = null,
    val modelName: String? = null,
    val modelYear: String? = null,
    val vehicleGeneration: String? = null,
    val brandIndicator: String? = null,
    val evStatus: String? = null,
    val odometer: String? = null,
)

/** Flattened, UI-friendly representation of a single enrolled car. */
data class Vehicle(
    val vin: String,
    val regId: String,
    val name: String,
    val model: String,
    val generation: String,
    val brandIndicator: String,
    val isEv: Boolean,
    val odometer: String? = null,
    /** The paint colour and trim the account lists for this car, when it lists them (see [paintOf]). */
    val colour: String? = null,
    val trim: String? = null,
    /** The model year, when the account lists it. */
    val modelYear: String? = null,
    /** Which seat functions the account says the car has, when it says (see [SeatCapability]). */
    val seatCapability: SeatCapability? = null,
)

// --- Vehicle status -------------------------------------------------------

@Serializable
data class VehicleStatusResponse(
    val vehicleStatus: VehicleStatus? = null,
)

@Serializable
data class VehicleStatus(
    val doorLock: Boolean? = null,
    val airCtrlOn: Boolean? = null,
    val engine: Boolean? = null,
    val acc: Boolean? = null,
    val trunkOpen: Boolean? = null,
    val hoodOpen: Boolean? = null,
    val defrost: Boolean? = null,
    val doorOpen: DoorOpen? = null,
    val windowOpen: WindowOpen? = null,
    val tirePressureLamp: TirePressureLamp? = null,
    val dte: Dte? = null,
    val airTemp: TempValue? = null,
    val battery: Battery12V? = null,
    val evStatus: EvStatus? = null,
    val dateTime: String? = null,
    // Last-known GPS, free with the status payload (no rate-limited findMyCar call).
    val vehicleLocation: VehicleLocation? = null,
    // Comfort / climate sub-features
    val steerWheelHeat: Int? = null,
    val sideBackWindowHeat: Int? = null,
    val sideMirrorHeat: Int? = null,
    val seatHeaterVentState: SeatHeaterVentState? = null,
    // Diagnostics / warnings
    val lowFuelLight: Boolean? = null,
    val washerFluidStatus: Boolean? = null,
    val breakOilStatus: Boolean? = null,
    val smartKeyBatteryWarning: Boolean? = null,
    val fuelLevel: Int? = null,
    val tirePressure: TirePressure? = null,
    /** Everything the car's answer reported, flattened and readable (see [ReportedFacts]); empty from an older cache. */
    val reported: Map<String, String> = emptyMap(),
) {
    /** True when the embedded location's last-known speed says the car is moving. */
    val isDriving: Boolean get() = (vehicleLocation?.speed?.value ?: 0.0) > 0.0
}

/** Per-window open state (0 closed, 1 open), like [DoorOpen]. */
@Serializable
data class WindowOpen(
    val frontLeft: Int? = null,
    val frontRight: Int? = null,
    val backLeft: Int? = null,
    val backRight: Int? = null,
) {
    val anyOpen: Boolean
        get() = anyOpen(frontLeft, frontRight, backLeft, backRight)
}

@Serializable
data class SeatHeaterVentState(
    val flSeatHeatState: Int? = null,
    val frSeatHeatState: Int? = null,
    val rlSeatHeatState: Int? = null,
    val rrSeatHeatState: Int? = null,
)

/**
 * Which seat functions the car's account says it has, when it says: only Hyundai/Genesis US lists
 * it (see the vehicle details). Most brands know only the current state, never the capability.
 */
data class SeatCapability(
    val driverHeat: Boolean = false,
    val driverCool: Boolean = false,
    val passHeat: Boolean = false,
    val passCool: Boolean = false,
    val rearLeftHeat: Boolean = false,
    val rearLeftCool: Boolean = false,
    val rearRightHeat: Boolean = false,
    val rearRightCool: Boolean = false,
    val wheel: Boolean = false,
)

/** Coarse combined tire-pressure status; per wheel is [TirePressureLamp]. */
@Serializable
data class TirePressure(
    val all: Int? = null,
)

/** Whether any of the 0 (closed) / 1 (open) readings says open. */
private fun anyOpen(vararg readings: Int?): Boolean = readings.any { it == 1 }

/** Per-door open state. The API encodes each door as 0 (closed) or 1 (open). */
@Serializable
data class DoorOpen(
    val frontLeft: Int? = null,
    val frontRight: Int? = null,
    val backLeft: Int? = null,
    val backRight: Int? = null,
) {
    val anyOpen: Boolean
        get() = anyOpen(frontLeft, frontRight, backLeft, backRight)
}

/** Tire-pressure warning lamp; generations use different key names, so both are captured and merged. */
@Serializable
data class TirePressureLamp(
    val tirePressureLampAll: Int? = null,
    val tirePressureWarningLampAll: Int? = null,
    val tirePressureLampFL: Int? = null,
    val tirePressureLampFR: Int? = null,
    val tirePressureLampRL: Int? = null,
    val tirePressureLampRR: Int? = null,
    val tirePressureWarningLampFrontLeft: Int? = null,
    val tirePressureWarningLampFrontRight: Int? = null,
    val tirePressureWarningLampRearLeft: Int? = null,
    val tirePressureWarningLampRearRight: Int? = null,
) {
    val all: Int? get() = tirePressureLampAll ?: tirePressureWarningLampAll
    val frontLeft: Int? get() = tirePressureLampFL ?: tirePressureWarningLampFrontLeft
    val frontRight: Int? get() = tirePressureLampFR ?: tirePressureWarningLampFrontRight
    val rearLeft: Int? get() = tirePressureLampRL ?: tirePressureWarningLampRearLeft
    val rearRight: Int? get() = tirePressureLampRR ?: tirePressureWarningLampRearRight

    /** True if any captured warning value is set. */
    val hasWarning: Boolean
        get() = listOf(all, frontLeft, frontRight, rearLeft, rearRight).any { it != null && it != 0 }
}

/** Distance-to-empty: [value] plus the API's own [unit] code (not resolved here). */
@Serializable
data class Dte(
    val value: Double? = null,
    val unit: Int? = null,
)

/** A climate setpoint: [value] is a string because the API sends it quoted; [unit] is the API's code. */
@Serializable
data class TempValue(
    val value: String? = null,
    val unit: Int? = null,
)

@Serializable
data class Battery12V(
    val batSoc: Int? = null,
    val batState: Int? = null,
    // batSignalReferenceValue omitted: some CCNC units send it as an object, which breaks parsing.
) {
    /** Every display goes through this. */
    val level: Int?
        get() = batSoc?.takeIf { it in 0..100 }

    /** Coarse 12V battery health from state of charge / state flag. */
    val health: String?
        get() = when {
            level == null -> null
            batState == 0 -> "Needs attention"
            level!! >= 75 -> "Good"
            level!! >= 50 -> "Fair"
            else -> "Low"
        }
}

@Serializable
data class EvStatus(
    val batteryCharge: Boolean? = null,
    val batteryStatus: Int? = null,
    val batteryPlugin: Int? = null,
    val drvDistance: List<DrvDistance> = emptyList(),
    val remainTime2: RemainTime2? = null,
    val reservChargeInfos: ReservChargeInfos? = null,
) {
    /** 0 = unplugged, 1 = fast (DC), 2 = portable/AC, [PLUG_TYPE_UNKNOWN] = plugged in, type not reported. */
    val pluggedInLabel: String?
        get() = when (batteryPlugin) {
            0 -> "Not plugged in"
            1 -> "Plugged in (DC fast)"
            2 -> "Plugged in (AC)"
            PLUG_TYPE_UNKNOWN -> "Plugged in"
            else -> null
        }

    companion object {
        /** Plugged in, type unreported (EU cars say only "fastened"). Not 1, which means DC fast elsewhere. */
        const val PLUG_TYPE_UNKNOWN = 3
    }

    /** Minutes until full, or null with no usable estimate (non-positive means none). */
    val minutesToFull: Int?
        // Rounded up: truncating 0.6 to 0 would read as "no estimate" while still charging.
        get() = remainTime2?.atc?.value?.takeIf { it > 0.0 }?.let { kotlin.math.ceil(it).toInt() }
}

@Serializable
data class RemainTime2(
    val atc: TimeValue? = null,
    val etc1: TimeValue? = null,
    val etc3: TimeValue? = null,
)

/** A remaining time reported by the API: [value] in minutes, [unit] the API's own unit code. */
@Serializable
data class TimeValue(
    val value: Double? = null,
    val unit: Int? = null,
)

/** The AC/DC target state-of-charge entries, looked up by plug type via [level]. */
@Serializable
data class ReservChargeInfos(
    val targetSOClist: List<TargetSOC> = emptyList(),
) {
    /** Target for [plugType] (0 = DC fast, 1 = AC); the list has no guaranteed order. */
    fun level(plugType: Int): Int? =
        targetSOClist.firstOrNull { it.plugType == plugType }?.targetSOClevel
}

/** One charge-limit entry: [plugType] (0 = DC fast, 1 = AC) and its target percent. */
@Serializable
data class TargetSOC(
    val plugType: Int? = null,
    val targetSOClevel: Int? = null,
)

/** Range for one energy source; only the first list entry (primary source) is read. */
@Serializable
data class DrvDistance(
    val rangeByFuel: RangeByFuel? = null,
)

/** The range value, nested one level below [DrvDistance]. */
@Serializable
data class RangeByFuel(
    val totalAvailableRange: Dte? = null,
)

/** Seat heat/vent levels for the US climate command (community-documented encoding). */
@Serializable
enum class SeatLevel(val apiValue: Int, val label: String) {
    HIGH_COOL(5, "High cool"),
    MED_COOL(4, "Med cool"),
    LOW_COOL(3, "Low cool"),
    OFF(0, "Off"),
    LOW_HEAT(6, "Low heat"),
    MED_HEAT(7, "Med heat"),
    HIGH_HEAT(8, "High heat");

    val isCool: Boolean get() = apiValue in 3..5
    val isHeat: Boolean get() = apiValue in 6..8

    companion object {
        fun fromApi(value: Int?): SeatLevel = entries.firstOrNull { it.apiValue == value } ?: OFF
    }
}

/** Steering-wheel heater level for the US Blue Link climate command (Off / Low / High). */
@Serializable
enum class WheelHeatLevel(val apiValue: Int, val label: String) {
    OFF(0, "Off"),
    LOW(1, "Low"),
    HIGH(2, "High");

    val isOn: Boolean get() = this != OFF

    companion object {
        fun fromApi(value: Int?): WheelHeatLevel = entries.firstOrNull { it.apiValue == value } ?: OFF
    }
}

/** The US Blue Link climate command: temperature, defrost, duration, and the seat/wheel heat levels. */
@Serializable
data class ClimateRequest(
    val tempF: Int,
    val defrost: Boolean,
    val durationMinutes: Int,
    val steeringWheelHeat: WheelHeatLevel = WheelHeatLevel.OFF,
    val seatFrontLeft: SeatLevel = SeatLevel.OFF,
    val seatFrontRight: SeatLevel = SeatLevel.OFF,
    val seatRearLeft: SeatLevel = SeatLevel.OFF,
    val seatRearRight: SeatLevel = SeatLevel.OFF,
)

/** A user-named, saved climate configuration for one car. */
@Serializable
data class ClimatePreset(
    val id: String,
    val name: String,
    val request: ClimateRequest,
)

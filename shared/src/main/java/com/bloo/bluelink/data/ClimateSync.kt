package com.bloo.bluelink.data

import kotlinx.serialization.Serializable

/** One car's live climate draft, shared by simultaneous compositions of its climate pebble (e.g. a pinned hotspot copy). */
@Serializable
data class ClimateSync(
    val activePresetId: String? = null,
    val tempF: Int = DEFAULT_CLIMATE_TEMP_F,
    val durationMinutes: Int = DEFAULT_CLIMATE_DURATION_MIN,
    val defrost: Boolean = false,
    val steering: Int = 0,
    val seatFrontLeft: Int = 0,
    val seatFrontRight: Int = 0,
    val seatRearLeft: Int = 0,
    val seatRearRight: Int = 0,
)

/** This request as a [ClimateSync] draft, seats and wheel as apiValue ints. */
fun ClimateRequest.toClimateSync(activePresetId: String?): ClimateSync =
    ClimateSync(
        activePresetId = activePresetId, tempF = tempF, durationMinutes = durationMinutes, defrost = defrost,
        steering = steeringWheelHeat.apiValue, seatFrontLeft = seatFrontLeft.apiValue,
        seatFrontRight = seatFrontRight.apiValue, seatRearLeft = seatRearLeft.apiValue,
        seatRearRight = seatRearRight.apiValue,
    )

package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [ClimateRequest.toClimateSync]: the draft two compositions of one car's climate pebble share.
 * Every seat and the wheel carry a distinct level here, so a swapped field in the mapping fails.
 */
class ClimateSyncTest {

    @Test fun mapsEveryFieldByItsApiValue() {
        val request = ClimateRequest(
            tempF = 72,
            defrost = true,
            durationMinutes = 15,
            steeringWheelHeat = WheelHeatLevel.HIGH,
            seatFrontLeft = SeatLevel.HIGH_HEAT,
            seatFrontRight = SeatLevel.LOW_COOL,
            seatRearLeft = SeatLevel.MED_HEAT,
            seatRearRight = SeatLevel.OFF,
        )
        assertEquals(
            ClimateSync(
                activePresetId = "preset-1",
                tempF = 72,
                durationMinutes = 15,
                defrost = true,
                steering = 2,
                seatFrontLeft = 8,
                seatFrontRight = 3,
                seatRearLeft = 7,
                seatRearRight = 0,
            ),
            request.toClimateSync(activePresetId = "preset-1"),
        )
    }

    @Test fun anOffRequestSyncsAsZerosAndNoPreset() {
        val request = ClimateRequest(tempF = DEFAULT_CLIMATE_TEMP_F, defrost = false, durationMinutes = 10)
        assertEquals(
            ClimateSync(
                activePresetId = null,
                tempF = DEFAULT_CLIMATE_TEMP_F,
                durationMinutes = 10,
                defrost = false,
                steering = 0,
                seatFrontLeft = 0,
                seatFrontRight = 0,
                seatRearLeft = 0,
                seatRearRight = 0,
            ),
            request.toClimateSync(activePresetId = null),
        )
    }
}

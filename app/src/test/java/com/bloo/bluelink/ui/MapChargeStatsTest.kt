package com.bloo.bluelink.ui

import com.bloo.bluelink.data.Dte
import com.bloo.bluelink.data.DrvDistance
import com.bloo.bluelink.data.EvStatus
import com.bloo.bluelink.data.RangeByFuel
import com.bloo.bluelink.data.UiState
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * [mapChargeStats]: the map bar's charge and range lines. The percent slot is never null —
 * a missing reading shows "--" — while the range slot is null when the car reports none, so
 * the host can recompose only on real text changes.
 */
class MapChargeStatsTest {

    private val evCar = Vehicle(
        vin = "V1", regId = "r1", name = "Car", model = "IONIQ 5",
        generation = "5", brandIndicator = "H", isEv = true,
    )
    private val gasCar = evCar.copy(vin = "V2", isEv = false)

    private fun evStatus(percent: Int?, rangeMi: Double?) = VehicleStatus(
        evStatus = EvStatus(
            batteryStatus = percent,
            drvDistance = rangeMi?.let { listOf(DrvDistance(RangeByFuel(Dte(value = it)))) } ?: emptyList(),
        ),
    )

    @Test fun evPercentAndRangeInEitherUnit() {
        val status = evStatus(percent = 80, rangeMi = 263.4)
        assertEquals("80%" to "263 mi", mapChargeStats(UiState(), status, evCar, metric = false))
        assertEquals("80%" to "424 km", mapChargeStats(UiState(), status, evCar, metric = true))
    }

    @Test fun gasReadsFuelAndDte() {
        val status = VehicleStatus(fuelLevel = 55, dte = Dte(value = 310.0))
        assertEquals("55%" to "310 mi", mapChargeStats(UiState(), status, gasCar, metric = false))
    }

    @Test fun missingReadingsShowDashPercentAndNullRange() {
        assertEquals("--" to null, mapChargeStats(UiState(), null, evCar, metric = false))
        assertEquals("--" to null, mapChargeStats(UiState(), VehicleStatus(), evCar, metric = false))
        val (pct, range) = mapChargeStats(UiState(), evStatus(percent = null, rangeMi = null), evCar, metric = false)
        assertEquals("--", pct)
        assertNull(range)
    }

    @Test fun percentWithoutRangeKeepsPercentAndNullRange() {
        val (pct, range) = mapChargeStats(UiState(), evStatus(percent = 42, rangeMi = null), evCar, metric = true)
        assertEquals("42%", pct)
        assertNull(range)
    }
}

package com.bloo.bluelink.wear

import com.bloo.bluelink.data.CarLabels
import com.bloo.bluelink.data.ClimatePreset
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.VehicleSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The climate tile's one decision: which rows a car gets, and what a press on each runs. */
class WearClimateTileRowsTest {
    private fun car(climateOn: Boolean?) = VehicleSnapshot(vin = "V", name = "Car", model = "M", isEv = true, climateOn = climateOn)

    private fun preset(id: String, name: String) = ClimatePreset(id, name, ClimateRequest(tempF = 70, defrost = false, durationMinutes = 10))

    private val detail: (ClimateRequest) -> String = { "${it.tempF}°" }

    @Test fun aLongPresetNameIsKeptWhole() {
        // The layout ellipsizes a name that does not fit; the model must never truncate it first.
        val long = "Morning commute warm-up with defrost"
        val rows = WearClimateTileRows.rows(car(climateOn = false), listOf(preset("1", long)), detail)
        assertEquals(long, rows[1].title)
    }

    @Test fun aRunningClimateOffersOnlyStop() {
        val rows = WearClimateTileRows.rows(car(climateOn = true), listOf(preset("1", "Warm")), detail)
        assertEquals(1, rows.size)
        assertEquals("climate_off", rows[0].key)
        assertTrue(rows[0].active)
        // What the tile actually shows, and it must be the face's own stop control (verified against WearFaceControls).
        assertEquals(CarLabels.STOP_CLIMATE, rows[0].title)
        assertEquals("Running", rows[0].subtitle)
    }

    @Test fun anIdleClimateOffersSmartThenThePhonesPresets() {
        val rows = WearClimateTileRows.rows(car(climateOn = false), listOf(preset("1", "Warm"), preset("2", "Cool")), detail)
        assertEquals(listOf("climate_smart", "preset:1"), rows.map { it.key })
        assertEquals(listOf("Smart climate", "Warm"), rows.map { it.title })
        assertEquals("70°", rows[1].subtitle)
    }

    @Test fun onlyAsManyPresetsAsFitAreShown() {
        val presets = (1..6).map { preset("$it", "P$it") }
        val rows = WearClimateTileRows.rows(car(climateOn = null), presets, detail)
        // Two rows total: the M3 compact buttons' pitch leaves room for the smart row and one preset.
        assertEquals(2, WearClimateTileRows.MAX_ROWS)
        assertEquals(WearClimateTileRows.MAX_ROWS, rows.size)
        assertEquals(listOf("climate_smart", "preset:1"), rows.map { it.key })
    }

    @Test fun aCarWithNoPresetsStillOffersSmartClimate() {
        val rows = WearClimateTileRows.rows(car(climateOn = false), emptyList(), detail)
        assertEquals(listOf("climate_smart"), rows.map { it.key })
    }

    @Test fun anOldReadingOfARunningClimateOffersTheStartsAgain() {
        val old = car(climateOn = true).copy(fetchedAt = System.currentTimeMillis() - 2 * 3_600_000L)
        val rows = WearClimateTileRows.rows(old, listOf(preset("1", "Warm")), detail)
        assertEquals(2, rows.size)
        assertEquals(WearFaceControls.CLIMATE_SMART_KEY, rows.first().key)
    }
}

package com.bloo.bluelink.ui

import com.bloo.bluelink.data.Powertrain
import com.bloo.bluelink.data.UiState
import com.bloo.bluelink.data.Vehicle
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [pinnablePebbles]: the movable pebbles offered for the hot seat — the car's sections minus
 * the fixed trio (summary, update, controls) and minus any section this car/device cannot
 * show (AI without Gemini Nano, trips without EV + ccNC + a trips endpoint).
 */
class PinnablePebblesTest {

    private fun car(vin: String = "V1", brand: String = "H", generation: String = "5", isEv: Boolean = true) = Vehicle(
        vin = vin, regId = "r-$vin", name = "Car", model = "IONIQ 5",
        generation = generation, brandIndicator = brand, isEv = isEv,
    )

    private val ev = car()

    @Test fun aDefaultEvCarPinsEverythingMovableExceptAi() {
        assertEquals(
            listOf("charge", "climate", "info", "location", "trips", "diagnostics"),
            pinnablePebbles(ev, UiState()),
        )
    }

    @Test fun aiPinsOnlyWhenSupportedAndEnabled() {
        val both = UiState(aiSupported = true, aiEnabled = true)
        assertEquals(
            listOf("charge", "climate", "ai", "info", "location", "trips", "diagnostics"),
            pinnablePebbles(ev, both),
        )
        assertEquals(
            listOf("charge", "climate", "info", "location", "trips", "diagnostics"),
            pinnablePebbles(ev, UiState(aiSupported = true)),
        )
        assertEquals(
            listOf("charge", "climate", "info", "location", "trips", "diagnostics"),
            pinnablePebbles(ev, UiState(aiEnabled = true)),
        )
    }

    @Test fun tripsNeedEvCcncAndATripsEndpoint() {
        val gas = car(isEv = false)
        assertEquals(
            listOf("charge", "climate", "info", "location", "diagnostics"),
            pinnablePebbles(gas, UiState()),
        )
        // The user's powertrain override counts: a gas-reporting car confirmed EV pins trips.
        assertEquals(
            listOf("charge", "climate", "info", "location", "trips", "diagnostics"),
            pinnablePebbles(gas, UiState(powertrains = mapOf(gas.vin to Powertrain.EV))),
        )
        // Kia's backend has no trips endpoint, and Gen5W is not served trips either.
        assertEquals(
            listOf("charge", "climate", "info", "location", "diagnostics"),
            pinnablePebbles(car(brand = "K"), UiState()),
        )
        assertEquals(
            listOf("charge", "climate", "info", "location", "diagnostics"),
            pinnablePebbles(car(generation = "2"), UiState()),
        )
    }

    @Test fun aCustomSectionOrderIsFollowedWithTheFixedTrioRemoved() {
        val state = UiState(sectionOrders = mapOf("V1" to listOf("trips", "summary", "climate", "controls")))
        assertEquals(listOf("trips", "climate"), pinnablePebbles(ev, state))
    }
}

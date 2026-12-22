package com.bloo.bluelink.car

import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.ui.strings.StringsEn
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the car detail page lists: every present fact, localized, absent ones left out. */
class CarFactsTest {
    @Test
    fun aFullCarListsEveryFact() {
        val car = VehicleSnapshot(
            vin = "V1", name = "My Car", model = "IONIQ 5", isEv = true,
            percent = 72, rangeMi = 214, locked = true, charging = true, climateOn = true,
        )
        assertEquals(
            listOf(
                "Battery" to "72%",
                "Range" to "214 mi",
                "Locked" to null,
                "Charging" to null,
                "Climate on" to null,
            ),
            carFacts(car, StringsEn).map { it.title to it.text },
        )
    }

    @Test
    fun missingValuesAreLeftOut() {
        val car = VehicleSnapshot(vin = "V1", name = "A", model = "x", isEv = true, locked = false, climateOn = false)
        assertEquals(
            listOf("Unlocked" to null, "Climate off" to null),
            carFacts(car, StringsEn).map { it.title to it.text },
        )
    }
}

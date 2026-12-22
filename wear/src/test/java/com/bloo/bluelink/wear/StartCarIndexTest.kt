package com.bloo.bluelink.wear

import com.bloo.bluelink.data.VehicleSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which car the watch opens on: tile first, then the phone's selection, then the first. */
class StartCarIndexTest {
    private fun car(vin: String) = VehicleSnapshot(vin = vin, name = vin, model = "x", isEv = true)
    private val cars = listOf(car("A"), car("B"), car("C"))

    @Test
    fun theTilesCarWins() {
        assertEquals(2, startCarIndex(cars, tileVin = "C", phoneVin = "B"))
    }

    @Test
    fun otherwiseThePhoneSelection() {
        assertEquals(1, startCarIndex(cars, tileVin = null, phoneVin = "B"))
        assertEquals(1, startCarIndex(cars, tileVin = "gone", phoneVin = "B"))
    }

    @Test
    fun nothingKnownIsTheFirst() {
        assertEquals(0, startCarIndex(cars, tileVin = null, phoneVin = null))
        assertEquals(0, startCarIndex(cars, tileVin = "x", phoneVin = "y"))
        assertEquals(0, startCarIndex(emptyList(), tileVin = "A", phoneVin = "B"))
    }
}

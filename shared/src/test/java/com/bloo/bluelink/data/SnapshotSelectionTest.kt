package com.bloo.bluelink.data

import com.bloo.bluelink.data.SnapshotStore.SnapshotData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Which car the app surfaces (tile, complication, car screen) act on. */
class SnapshotSelectionTest {
    private fun car(vin: String) = VehicleSnapshot(vin = vin, name = vin, model = "x", isEv = true)

    @Test
    fun theSelectedVinWins() {
        val snap = SnapshotData(listOf(car("A"), car("B")), selectedVin = "B")
        assertEquals("B", snap.selected?.vin)
    }

    @Test
    fun otherwiseTheFirstCar() {
        assertEquals("A", SnapshotData(listOf(car("A"), car("B")), selectedVin = null).selected?.vin)
        assertEquals("A", SnapshotData(listOf(car("A"), car("B")), selectedVin = "gone").selected?.vin)
    }

    @Test
    fun noCarsMeansNoSelection() {
        assertNull(SnapshotData(emptyList(), selectedVin = "A").selected)
    }
}

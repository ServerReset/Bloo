package com.bloo.bluelink.car

import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.VehicleSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals

class CarLinesTest {
    private fun snap(vararg cars: VehicleSnapshot) =
        SnapshotStore.SnapshotData(vehicles = cars.toList(), selectedVin = null)

    @Test
    fun noCarsMeansNoRows() {
        assertEquals(emptyList(), carLines(snap()))
    }

    @Test
    fun aCarShowsItsStatusInOneLine() {
        val line = carLines(
            snap(VehicleSnapshot(vin = "V1", name = "My Car", model = "IONIQ 5", isEv = true, percent = 72, rangeMi = 214, locked = true)),
        ).single()
        assertEquals("My Car", line.name)
        assertEquals("72% · 214 mi · Locked", line.detail)
    }

    @Test
    fun chargingAndClimateAreNamed() {
        val line = carLines(
            snap(VehicleSnapshot(vin = "V1", name = "Weekend", model = "EV6", isEv = true, percent = 45, charging = true, climateOn = true)),
        ).single()
        assertEquals("45% · Charging · Climate on", line.detail)
    }

    @Test
    fun unlockedIsNamed() {
        val line = carLines(
            snap(VehicleSnapshot(vin = "V1", name = "A", model = "x", isEv = true, locked = false)),
        ).single()
        assertEquals("Unlocked", line.detail)
    }

    @Test
    fun aCarWithoutStatusSaysSo() {
        val line = carLines(snap(VehicleSnapshot(vin = "V1", name = "New", model = "x", isEv = false))).single()
        assertEquals("No status yet", line.detail)
    }
}

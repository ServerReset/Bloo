package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The headline-reading helpers every surface shares: which percent and range a car shows
 * ([percentFor]/[rangeMiFor]), when an embedded GPS fix is usable ([toGeoLocation]), and which
 * open positions a door/window map names ([DoorOpen.openLabels]/[WindowOpen.openLabels], the
 * canonical tokens [posLabel] then words). Pinned directly because the UI tests exercise them
 * only through whole screens.
 */
class VehicleStatusReadingsTest {

    private fun evStatus(battery: Int? = null, rangeMi: Double? = null) = EvStatus(
        batteryStatus = battery,
        drvDistance = listOf(DrvDistance(rangeByFuel = rangeMi?.let { RangeByFuel(Dte(value = it)) })),
    )

    // ---- percentFor ----

    @Test fun percentForReadsBatteryForEvAndFuelOtherwise() {
        val ev = VehicleStatus(evStatus = evStatus(battery = 80), fuelLevel = 55)
        assertEquals(80, ev.percentFor(hasBattery = true))
        assertEquals(55, ev.percentFor(hasBattery = false))
    }

    @Test fun percentForIsNullWhenTheChosenReadingIsMissing() {
        assertNull(VehicleStatus(fuelLevel = 55).percentFor(hasBattery = true)) // EV with no EvStatus yet
        assertNull(VehicleStatus(evStatus = evStatus()).percentFor(hasBattery = true))
        assertNull(VehicleStatus(evStatus = evStatus(battery = 80)).percentFor(hasBattery = false)) // gas, no fuel reading
    }

    // ---- rangeMiFor ----

    @Test fun rangeMiForPrefersTheBatteryRangeThenFallsBackToDte() {
        val full = VehicleStatus(evStatus = evStatus(rangeMi = 263.4), dte = Dte(value = 250.0))
        assertEquals(263.4, full.rangeMiFor(hasBattery = true))
        val noBatteryRange = VehicleStatus(evStatus = evStatus(), dte = Dte(value = 250.0))
        assertEquals(250.0, noBatteryRange.rangeMiFor(hasBattery = true))
    }

    @Test fun rangeMiForGasReadsDteOnly() {
        val gas = VehicleStatus(evStatus = evStatus(rangeMi = 263.4), dte = Dte(value = 310.0))
        assertEquals(310.0, gas.rangeMiFor(hasBattery = false))
        assertNull(VehicleStatus().rangeMiFor(hasBattery = true))
        assertNull(VehicleStatus().rangeMiFor(hasBattery = false))
    }

    // ---- toGeoLocation ----

    private fun located(lat: Double?, lon: Double?, speed: Double? = null) = VehicleStatus(
        vehicleLocation = VehicleLocation(coord = Coord(lat = lat, lon = lon), speed = speed?.let { Speed(value = it) }),
    )

    @Test fun toGeoLocationNeedsBothCoordinates() {
        assertEquals(GeoLocation(37.4, -122.1, 12.0), located(37.4, -122.1, speed = 12.0).toGeoLocation())
        assertEquals(GeoLocation(37.4, -122.1), located(37.4, -122.1).toGeoLocation())
        assertNull(located(37.4, null).toGeoLocation()) // a fresh lat must never pair with a stale lon
        assertNull(located(null, -122.1).toGeoLocation())
        assertNull(VehicleStatus().toGeoLocation())
        val none: VehicleStatus? = null
        assertNull(none.toGeoLocation())
    }

    // ---- openLabels ----

    @Test fun openLabelsNamesOnlyTheOpenPositionsInOrder() {
        assertEquals(
            listOf("front-left", "rear-right"),
            DoorOpen(frontLeft = 1, frontRight = 0, backLeft = null, backRight = 1).openLabels(),
        )
        assertEquals(
            listOf("front-right", "rear-left"),
            WindowOpen(frontLeft = 0, frontRight = 1, backLeft = 1, backRight = 0).openLabels(),
        )
        assertEquals(emptyList(), DoorOpen().openLabels())
        // Only exactly 1 is open; other codes report nothing.
        assertEquals(emptyList(), DoorOpen(frontLeft = 2, frontRight = -1).openLabels())
    }

    @Test fun aRangeOfNothingWithChargeToSpareIsNoReading() {
        val good = VehicleStatus(evStatus = evStatus(battery = 68, rangeMi = 185.0))
        val blank = VehicleStatus(evStatus = evStatus(battery = 68, rangeMi = 0.0), dte = Dte(value = 0.0))
        assertNull(blank.rangeMiFor(hasBattery = true))
        assertEquals(185.0, blank.keepingRangeOf(good, hasBattery = true).rangeMiFor(hasBattery = true))
        // A real change is never held back, and an empty battery really has no range.
        val lower = VehicleStatus(evStatus = evStatus(battery = 60, rangeMi = 160.0))
        assertEquals(160.0, lower.keepingRangeOf(good, hasBattery = true).rangeMiFor(hasBattery = true))
        assertEquals(0.0, VehicleStatus(evStatus = evStatus(battery = 1, rangeMi = 0.0)).rangeMiFor(hasBattery = true))
    }
}

package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The app's save of every car keeps a newer status another writer stored, and never drops what it does not know. */
class SnapshotReconcileTest {
    private fun snap(name: String = "Car", locked: Boolean? = null, percent: Int? = null, fetchedAt: Long = 0L, place: String? = null) =
        VehicleSnapshot(vin = "V", name = name, model = "M", isEv = true, locked = locked, percent = percent, fetchedAt = fetchedAt, place = place)

    @Test fun aNewerStoredStatusWins() {
        // The widget locked the car at 2000; the app still holds its 1000 reading of "unlocked".
        val stored = snap(locked = true, percent = 80, fetchedAt = 2_000)
        val app = snap(name = "Renamed", locked = false, percent = 70, fetchedAt = 1_000)
        val saved = app.reconciledWith(stored)
        assertEquals(true, saved.locked, "the widget's lock is kept")
        assertEquals(80, saved.percent)
        assertEquals(2_000, saved.fetchedAt, "and its time, not the app's")
        assertEquals("Renamed", saved.name, "identity still comes from the app")
    }

    @Test fun aNewerAppStatusWins() {
        val stored = snap(locked = true, fetchedAt = 1_000)
        val app = snap(locked = false, fetchedAt = 2_000)
        assertEquals(false, app.reconciledWith(stored).locked)
    }

    @Test fun whatTheWinnerLacksIsFilledFromTheOther() {
        val stored = snap(locked = true, percent = null, fetchedAt = 2_000)
        val app = snap(locked = false, percent = 70, fetchedAt = 1_000)
        assertEquals(70, app.reconciledWith(stored).percent)
    }

    @Test fun aPlaceNameTheAppNeverSetsIsKept() {
        val stored = snap(place = "Home", fetchedAt = 1_000)
        assertEquals("Home", snap(fetchedAt = 2_000).reconciledWith(stored).place)
    }

    // Every field set to a different value in the two snapshots, so a full-object equality pin
    // fails if a status field ever stops being carried (or an identity field starts being).
    private fun full(
        tag: String, percent: Int, fetchedAt: Long,
    ) = VehicleSnapshot(
        vin = "V-$tag", name = "Name-$tag", model = "Model-$tag", isEv = tag == "this",
        hasBattery = tag == "this", regId = "R-$tag", generation = "G-$tag", brandIndicator = "B-$tag",
        percent = percent, rangeMi = percent + 1, rangeMiExact = percent + 0.5,
        locked = tag == "this", charging = tag != "this", climateOn = tag == "this", engineOn = tag != "this",
        lat = percent + 0.1, lon = percent + 0.2, place = "Place-$tag", speedMph = percent + 0.3,
        updated = "upd-$tag", fetchedAt = fetchedAt, odometer = "odo-$tag", licensePlate = "PLATE-$tag",
        lastServiceMiles = percent + 2, serviceIntervalMiles = percent + 3,
        chargeLimitPct = percent + 4, chargeMinutes = percent + 5,
        comfortCaps = "caps-$tag", comfortModel = "cm-$tag",
    )

    @Test fun withStatusOfCarriesEveryStatusFieldAndNoIdentityField() {
        val mine = full("this", percent = 10, fetchedAt = 1_000)
        val other = full("other", percent = 20, fetchedAt = 2_000)
        // Identity, user-entered and learned fields stay mine; every status field becomes other's.
        val expected = VehicleSnapshot(
            vin = mine.vin, name = mine.name, model = mine.model, isEv = mine.isEv,
            hasBattery = mine.hasBattery, regId = mine.regId, generation = mine.generation,
            brandIndicator = mine.brandIndicator,
            percent = other.percent, rangeMi = other.rangeMi, rangeMiExact = other.rangeMiExact,
            locked = other.locked, charging = other.charging, chargeMinutes = other.chargeMinutes,
            climateOn = other.climateOn, engineOn = other.engineOn,
            lat = other.lat, lon = other.lon, place = mine.place, speedMph = other.speedMph,
            updated = other.updated, fetchedAt = other.fetchedAt, odometer = mine.odometer,
            licensePlate = mine.licensePlate, lastServiceMiles = mine.lastServiceMiles,
            serviceIntervalMiles = mine.serviceIntervalMiles,
            chargeLimitPct = other.chargeLimitPct,
            comfortCaps = mine.comfortCaps, comfortModel = mine.comfortModel,
        )
        assertEquals(expected, mine.withStatusOf(other))
    }

    @Test fun keepingStatusOfFillsGapsAndChargeMinutesFollowsCharging() {
        val old = full("other", percent = 20, fetchedAt = 2_000)
        // This snapshot knows only that it is locked; everything else is a gap.
        val sparse = VehicleSnapshot(
            vin = "V-this", name = "Name-this", model = "Model-this", isEv = true,
            locked = true, chargeMinutes = 99, fetchedAt = 0L,
        )
        val filled = sparse.keepingStatusOf(old)
        assertEquals(true, filled.locked, "its own reading stands")
        assertEquals(20, filled.percent, "gaps fill from the other snapshot")
        assertEquals(20.5, filled.rangeMiExact)
        assertEquals(old.lat, filled.lat)
        assertEquals(old.chargeLimitPct, filled.chargeLimitPct)
        // charging is unknown here, so the charge figure is the other snapshot's, not the stray 99.
        assertEquals(old.chargeMinutes, filled.chargeMinutes)
        // fetchedAt 0 means unknown, so it follows the same gap rule.
        assertEquals(2_000, filled.fetchedAt)
        // But a snapshot that says whether the car charges owns its figure, even when that is null.
        val chargingKnown = sparse.copy(charging = false, chargeMinutes = null, fetchedAt = 5L)
        val kept = chargingKnown.keepingStatusOf(old)
        assertNull(kept.chargeMinutes)
        assertEquals(5L, kept.fetchedAt)
    }

    @Test fun equalFetchTimesKeepThisStatusWithGapsFilled() {
        val stored = snap(locked = true, percent = 80, fetchedAt = 1_000)
        val app = snap(locked = false, percent = null, fetchedAt = 1_000)
        val saved = app.reconciledWith(stored)
        assertEquals(false, saved.locked, "a tie keeps this snapshot's status")
        assertEquals(80, saved.percent, "with its gaps still filled from the other")
    }
}

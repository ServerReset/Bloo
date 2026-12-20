package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * [Vehicle.toSnapshot]: the minimal snapshot a background caller with no UI state saves. It
 * carries identity only — every status field starts at its unknown default — and [hasBattery]
 * defaults to what the API said the car is.
 */
class ToSnapshotTest {

    private val car = Vehicle(
        vin = "KMHJ123",
        regId = "r-9",
        name = "Daisy",
        model = "2024 IONIQ 5",
        modelYear = "2024",
        generation = "5",
        brandIndicator = "H",
        isEv = true,
    )

    @Test fun carriesIdentityAndNothingElse() {
        val snap = car.toSnapshot()
        assertEquals(
            VehicleSnapshot(
                vin = "KMHJ123",
                name = "Daisy",
                model = "2024 IONIQ 5",
                isEv = true,
                hasBattery = true,
                regId = "r-9",
                generation = "5",
                brandIndicator = "H",
            ),
            snap,
        )
        // Status starts unknown, not zeroed-meaning-something.
        assertEquals(null, snap.percent)
        assertEquals(null, snap.rangeMi)
        assertEquals(null, snap.locked)
        assertEquals(0L, snap.fetchedAt)
        assertEquals(null, snap.place)
    }

    @Test fun hasBatteryDefaultsToIsEvAndAnOverrideWins() {
        assertTrue(car.toSnapshot().hasBattery)
        // A PHEV the API reports as gas, confirmed by the user: battery without isEv.
        val phev = car.copy(isEv = false)
        assertFalse(phev.toSnapshot().hasBattery)
        assertTrue(phev.toSnapshot(hasBattery = true).hasBattery)
        assertFalse(car.toSnapshot(hasBattery = false).hasBattery)
    }
}

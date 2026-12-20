package com.bloo.bluelink.wear

import com.bloo.bluelink.data.VehicleSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a complication adds to its spoken description about the reading's age. */
class SpokenAgeTest {
    private fun car(fetchedAt: Long) = VehicleSnapshot(vin = "V", name = "Car", model = "M", isEv = true, fetchedAt = fetchedAt)

    @Test fun `an old reading owns up to its age`() {
        // Over half an hour old is stale; two hours reads as such.
        assertEquals(", updated 2 hr ago", car(System.currentTimeMillis() - 2 * 3_600_000L).spokenAge(WearStringsEn))
    }

    @Test fun `a fresh reading says nothing about time`() {
        assertEquals("", car(System.currentTimeMillis()).spokenAge(WearStringsEn))
        // No timestamp at all is not "stale" either.
        assertEquals("", car(0L).spokenAge(WearStringsEn))
    }
}

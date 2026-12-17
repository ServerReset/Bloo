package com.bloo.bluelink.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a seat setting is: the person's own choice, else the car's account, else the app's default. */
class SeatConfigDefaultsTest {
    @Test fun `the car's capability fills in for an unset seat`() {
        val c = seatConfigFrom(
            mutablePreferencesOf(), "V",
            SeatCapability(driverHeat = true, rearLeftHeat = true, wheel = true),
        )
        assertEquals(true, c.driverHeat)
        assertEquals(true, c.rearLeftHeat)
        assertEquals(true, c.steeringWheel)
        assertEquals(false, c.rearRightHeat, "a seat the account doesn't list is not offered")
        assertEquals(false, c.passHeat)
    }

    @Test fun `a chosen setting wins over the car's account`() {
        val c = seatConfigFrom(
            mutablePreferencesOf(booleanPreferencesKey("seat_dh_V") to false), "V",
            SeatCapability(driverHeat = true),
        )
        assertEquals(false, c.driverHeat)
    }

    @Test fun `no capability keeps today's defaults`() {
        val c = seatConfigFrom(mutablePreferencesOf(), "V", null)
        assertEquals(true, c.driverHeat)
        assertEquals(true, c.passHeat)
        assertEquals(false, c.rearLeftHeat)
        assertEquals(false, c.steeringWheel)
    }
}

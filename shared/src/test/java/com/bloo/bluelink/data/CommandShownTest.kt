package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** "Shown in the car" is read back from the car's state, never taken from the car accepting a command. */
class CommandShownTest {
    private fun car(locked: Boolean? = null, climate: Boolean? = null, charging: Boolean? = null) =
        VehicleSnapshot(vin = "V", name = "Car", model = "IONIQ 5", isEv = true, locked = locked, climateOn = climate, charging = charging)

    @Test fun aLockIsShownOnlyWhenTheCarReportsLocked() {
        assertEquals(false, commandShowsDone(CarAction.LOCK, car(locked = false), car(locked = false)))
        assertEquals(true, commandShowsDone(CarAction.LOCK, car(locked = false), car(locked = true)))
        assertEquals(true, commandShowsDone(CarAction.UNLOCK, car(locked = true), car(locked = false)))
    }

    @Test fun anUnknownStateIsNotShown() {
        assertEquals(false, commandShowsDone(CarAction.LOCK, car(locked = false), car(locked = null)))
        assertEquals(false, commandShowsDone(CarAction.LOCK, car(locked = false), null))
    }

    @Test fun aToggleIsShownOnlyWhenItChanged() {
        assertEquals(true, commandShowsDone(CarAction.TOGGLE_CLIMATE, car(climate = false), car(climate = true)))
        assertEquals(false, commandShowsDone(CarAction.TOGGLE_CLIMATE, car(climate = false), car(climate = false)))
        assertEquals(false, commandShowsDone(CarAction.TOGGLE_CHARGE, null, car(charging = true)))
    }

    @Test fun climateAndChargeCommandsReadTheirOwnState() {
        assertEquals(true, commandShowsDone(CarAction.CLIMATE_ON, car(climate = false), car(climate = true)))
        assertEquals(true, commandShowsDone(CarAction.CHARGE_OFF, car(charging = true), car(charging = false)))
    }

    @Test fun anActionWithNoStateHasNothingToConfirm() {
        assertNull(commandShowsDone(CarAction.LOCATE, car(locked = false), car(locked = false)))
        assertNull(commandShowsDone("horn", null, null))
    }
}

package com.bloo.bluelink.wear

import com.bloo.bluelink.data.VehicleSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class WearFaceDetailTest {
    private val car = VehicleSnapshot(vin = "VIN1", name = "Car", model = "Ioniq", isEv = true)
    private val s = WearStringsEn

    @Test fun lockQuartersSayTheLockState() {
        assertEquals("Locked", WearFaceControls.detail("lock", car.copy(locked = true), s))
        assertEquals("Unlocked", WearFaceControls.detail("unlock_only", car.copy(locked = false), s))
        assertEquals("", WearFaceControls.detail("lock", car, s))
    }

    @Test fun chargeQuarterShowsTheTimeToFullWhileCharging() {
        assertEquals("1h 55m", WearFaceControls.detail("charge", car.copy(charging = true, chargeMinutes = 115, chargeLimitPct = 80), s))
    }

    @Test fun chargeQuarterShowsTheLimitWhenNotCharging() {
        assertEquals("80%", WearFaceControls.detail("charge", car.copy(charging = false, chargeLimitPct = 80), s))
        assertEquals("", WearFaceControls.detail("charge", car, s))
    }

    @Test fun climateQuartersSayTheyRunOnlyWhenOn() {
        assertEquals(s.climateRunningWord, WearFaceControls.detail("climate", car.copy(climateOn = true), s))
        assertEquals("", WearFaceControls.detail("climate", car.copy(climateOn = false), s))
        assertEquals(s.climateRunningWord, WearFaceControls.detail("climate_on", car.copy(climateOn = true), s))
    }

    @Test fun otherQuartersHaveNoDetail() {
        assertEquals("", WearFaceControls.detail("flash", car.copy(locked = true, charging = true), s))
        assertEquals("", WearFaceControls.detail("refresh", car.copy(climateOn = true), s))
    }
}

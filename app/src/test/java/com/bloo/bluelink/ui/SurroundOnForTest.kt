package com.bloo.bluelink.ui

import com.bloo.bluelink.data.SurroundViewAccess
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehiclePlatform
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * [surroundOnFor]: the flow-held-map wiring into the shared [com.bloo.bluelink.data.surroundViewShown]
 * rule (itself pinned in SurroundViewAccessTest). What is pinned here is the wiring: the head-unit
 * choice map by VIN (with the car's own generation as fallback), the trim, and this car's access
 * and refused entries — and only this car's.
 */
class SurroundOnForTest {

    private fun car(vin: String = "V1", generation: String, trim: String? = "LIMITED") = Vehicle(
        vin = vin, regId = "r-$vin", name = "Car", model = "IONIQ 5",
        generation = generation, brandIndicator = "H", isEv = true, trim = trim,
    )

    private val gen5w = car(generation = "2")
    private val ccNCCar = car(generation = "5")

    @Test fun aGen5wCarNeverShowsEvenWithAccessOn() {
        assertFalse(surroundOnFor(gen5w, hasFeature = true, headUnits = emptyMap(), surround = SurroundUi(access = mapOf("V1" to SurroundViewAccess.ON))))
    }

    @Test fun aHeadUnitOverrideToCcNCLetsItShow() {
        val ui = SurroundUi(access = mapOf("V1" to SurroundViewAccess.AUTO))
        assertFalse(surroundOnFor(gen5w, hasFeature = true, headUnits = emptyMap(), surround = ui))
        assertTrue(
            surroundOnFor(gen5w, hasFeature = true, headUnits = mapOf("V1" to VehiclePlatform.CCNC), surround = ui),
        )
        // Another car's override does not leak onto this one.
        assertFalse(
            surroundOnFor(gen5w, hasFeature = true, headUnits = mapOf("OTHER" to VehiclePlatform.CCNC), surround = ui),
        )
    }

    @Test fun autoFollowsTheTrimAndOnOverridesIt() {
        // No access entries at all: AUTO by default, so only a LIMITED trim shows.
        assertTrue(surroundOnFor(ccNCCar, hasFeature = true, headUnits = emptyMap(), surround = SurroundUi()))
        val sel = car(generation = "5", trim = "SEL")
        assertFalse(surroundOnFor(sel, hasFeature = true, headUnits = emptyMap(), surround = SurroundUi()))
        assertTrue(
            surroundOnFor(sel, hasFeature = true, headUnits = emptyMap(), surround = SurroundUi(access = mapOf("V1" to SurroundViewAccess.ON))),
        )
        assertFalse(
            surroundOnFor(ccNCCar, hasFeature = true, headUnits = emptyMap(), surround = SurroundUi(access = mapOf("V1" to SurroundViewAccess.OFF))),
        )
    }

    @Test fun refusedAndFeatureGateWinOverEverything() {
        val on = SurroundUi(access = mapOf("V1" to SurroundViewAccess.ON))
        assertFalse(surroundOnFor(ccNCCar, hasFeature = false, headUnits = emptyMap(), surround = on))
        assertFalse(
            surroundOnFor(
                ccNCCar, hasFeature = true, headUnits = emptyMap(),
                surround = SurroundUi(access = mapOf("V1" to SurroundViewAccess.ON), refused = mapOf("V1" to true)),
            ),
        )
        // Another car's refusal is not this car's.
        assertTrue(
            surroundOnFor(
                ccNCCar, hasFeature = true, headUnits = emptyMap(),
                surround = SurroundUi(access = mapOf("V1" to SurroundViewAccess.ON), refused = mapOf("OTHER" to true)),
            ),
        )
    }
}

package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the account's vehicle details say about a car's seats and wheel. */
class SeatCapabilityTest {
    private fun details(json: String) = Json.parseToJsonElement(json).jsonObject

    @Test fun `the Ioniq 5 shape maps front heat-cool, rear heat and the wheel`() {
        val caps = seatCapabilityOf(
            details(
                """{"steeringWheelHeatCapable":"YES","seatConfigurations":{"seatConfigs":[
                    {"heatingCapable":"YES","ventCapable":"YES","supportedLevels":"2,6,7,8,3,4,5","seatLocationID":"1"},
                    {"heatingCapable":"YES","ventCapable":"YES","supportedLevels":"2,6,7,8,3,4,5","seatLocationID":"2"},
                    {"heatingCapable":"YES","ventCapable":"NO","supportedLevels":"2,6,8","seatLocationID":"3"},
                    {"heatingCapable":"YES","ventCapable":"NO","supportedLevels":"2,6,8","seatLocationID":"4"}]}}""",
            ),
        )!!
        assertEquals(
            SeatCapability(
                driverHeat = true, driverCool = true, passHeat = true, passCool = true,
                rearLeftHeat = true, rearRightHeat = true, wheel = true,
            ),
            caps,
        )
    }

    @Test fun `the supported levels alone say what a seat can do`() {
        val caps = seatCapabilityOf(
            details("""{"seatConfigurations":{"seatConfigs":[{"supportedLevels":"2,3,4,5","seatLocationID":"1"}]}}"""),
        )!!
        assertEquals(false, caps.driverHeat, "levels 3-5 name cooling only")
        assertEquals(true, caps.driverCool)
    }

    @Test fun `nothing said is null, not everything off`() {
        assertNull(seatCapabilityOf(details("""{"vin":"X","modelYear":"2025"}""")))
        assertNull(seatCapabilityOf(details("""{"seatConfigurations":{"seatConfigs":[]}}""")))
    }
}

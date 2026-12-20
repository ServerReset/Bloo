package com.bloo.bluelink.ui

import com.bloo.bluelink.data.ComfortCaps
import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.ui.strings.StringsEn
import com.bloo.bluelink.ui.strings.StringsEs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The seat matrix in one place ([SeatPositions]): each position's persisted flag keys, its
 * heat/cool reads off [SeatConfig], and its localized label. A swapped lambda or renamed key
 * here silently heats the wrong seat or orphans stored settings, so the whole matrix is pinned.
 */
class SeatMatrixTest {

    private fun config(
        driverHeat: Boolean = false, driverCool: Boolean = false,
        passHeat: Boolean = false, passCool: Boolean = false,
        rearLeftHeat: Boolean = false, rearLeftCool: Boolean = false,
        rearRightHeat: Boolean = false, rearRightCool: Boolean = false,
        steeringWheel: Boolean = false,
    ) = SeatConfig(
        driverHeat = driverHeat, driverCool = driverCool,
        passHeat = passHeat, passCool = passCool,
        rearLeftHeat = rearLeftHeat, rearLeftCool = rearLeftCool,
        rearRightHeat = rearRightHeat, rearRightCool = rearRightCool,
        steeringWheel = steeringWheel,
    )

    @Test fun positionsCarryThePersistedFlagKeysInOrder() {
        assertEquals(listOf("dh", "ph", "rlh", "rrh"), SeatPositions.map { it.heatKey })
        assertEquals(listOf("dc", "pc", "rlc", "rrc"), SeatPositions.map { it.coolKey })
        assertEquals(
            listOf("Driver", "Front passenger", "Rear left", "Rear right"),
            SeatPositions.map { it.label },
        )
    }

    @Test fun eachPositionReadsOnlyItsOwnSeatsFlags() {
        val heatOnly = listOf(
            config(driverHeat = true), config(passHeat = true),
            config(rearLeftHeat = true), config(rearRightHeat = true),
        )
        val coolOnly = listOf(
            config(driverCool = true), config(passCool = true),
            config(rearLeftCool = true), config(rearRightCool = true),
        )
        SeatPositions.forEachIndexed { index, pos ->
            assertTrue(heatOnly[index].let { pos.heat(it) }, "${pos.label} must read its own heat flag")
            assertFalse(heatOnly[index].let { pos.cool(it) })
            assertTrue(coolOnly[index].let { pos.cool(it) }, "${pos.label} must read its own cool flag")
            assertFalse(coolOnly[index].let { pos.heat(it) })
            // And no other seat's heat-only config turns this position's heat on.
            heatOnly.forEachIndexed { other, cfg ->
                if (other != index) assertFalse(pos.heat(cfg), "${pos.label} heat leaked from seat $other")
            }
        }
    }

    @Test fun labelsReadInTheActiveLanguageWithRearRightAsTheFallback() {
        assertEquals(
            listOf("Driver", "Front passenger", "Rear left", "Rear right"),
            SeatPositions.map { seatPositionLabel(it, StringsEn) },
        )
        assertEquals(
            listOf("Conductor", "Pasajero delantero", "Trasero izquierdo", "Trasero derecho"),
            SeatPositions.map { seatPositionLabel(it, StringsEs) },
        )
        val unknown = SeatPosition("?", "zz", "zc", { false }, { false })
        assertEquals("Rear right", seatPositionLabel(unknown, StringsEn))
    }

    @Test fun comfortCapsOfCarriesEverySeatAndTheWheel() {
        val seat = config(
            driverHeat = true, passCool = true, rearLeftHeat = true, steeringWheel = true,
        )
        assertEquals(
            ComfortCaps(
                driverHeat = true, driverCool = false,
                passHeat = false, passCool = true,
                rearLeftHeat = true, rearLeftCool = false,
                rearRightHeat = false, rearRightCool = false,
                wheel = true,
            ),
            comfortCapsOf(seat),
        )
        assertEquals(ComfortCaps(), comfortCapsOf(config()))
    }
}

package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals

/** The report's State section: what is on, what is blocked, and what each car is -- no VIN, no name. */
class ReportStateTest {
    private val base = ReportState(
        notifications = true, bluetooth = true, activity = false, backgroundUnrestricted = false,
        watchAppInstalled = true, autoLockOn = 1, carsKnown = 2, autoLockLast = listOf("LOCKED"),
        cars = listOf(
            CarState(
                "Kia", ev = true, gen5w = true,
                seats = SeatCapability(driverHeat = true, driverCool = true, rearLeftHeat = true, wheel = true),
            ),
            CarState("Hyundai", ev = false, gen5w = false, seats = null),
        ),
    )

    @Test fun `the state section is plain lines`() {
        assertEquals(
            """
            Permissions: notifications=yes, bluetooth=yes, activity recognition=no, background=restricted
            Watch: app installed=yes
            AutoLock: on for 1 of 2 car(s); last LOCKED
            Cars:
              Kia EV Gen5W: front heat+cool, rear heat, wheel
              Hyundai GAS ccNC: seats not reported
            """.trimIndent(),
            formatReportState(base).trimEnd(),
        )
    }

    @Test fun `no cars and nothing ran is short`() {
        assertEquals(
            """
            Permissions: notifications=no, bluetooth=no, activity recognition=no, background=unrestricted
            Watch: app installed=no
            AutoLock: on for 0 of 0 car(s)
            Cars: none
            """.trimIndent(),
            formatReportState(
                base.copy(
                    cars = emptyList(), carsKnown = 0, autoLockOn = 0, autoLockLast = emptyList(),
                    notifications = false, bluetooth = false, backgroundUnrestricted = true, watchAppInstalled = false,
                ),
            ).trimEnd(),
        )
    }

    @Test fun `a capability with nothing on it says so`() {
        assertEquals("no seat features", seatCapabilityWords(SeatCapability()))
        assertEquals("seats not reported", seatCapabilityWords(null))
        assertEquals("front cool", seatCapabilityWords(SeatCapability(driverCool = true)))
    }
}

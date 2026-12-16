package com.bloo.bluelink.widget

import com.bloo.bluelink.data.VehicleSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The detail line the roomiest widget layouts show: whichever parts the car knows, in one line. */
class DetailLineTest {
    private fun car(limit: Int? = null, odometer: String? = null, service: Int? = null) = VehicleSnapshot(
        vin = "V", name = "Car", model = "M", isEv = true,
        chargeLimitPct = limit, odometer = odometer, lastServiceMiles = service,
    )

    @Test fun `nothing known is no line`() {
        assertNull(car().detailLine())
        // A blank odometer is not a part.
        assertNull(car(odometer = " ").detailLine())
    }

    @Test fun `each known part stands alone`() {
        assertEquals("Limit 80%", car(limit = 80).detailLine())
        assertEquals("Odo 12,480 mi", car(odometer = "12,480 mi").detailLine())
        assertEquals("Service 300 mi", car(service = 300).detailLine())
    }

    @Test fun `the parts are separated, and only the service converts`() {
        // The odometer is the car's own string (it carries its unit); the service distance is miles and converts.
        assertEquals(
            "Limit 80%   ·   Odo 12,480 mi   ·   Service 483 km",
            car(limit = 80, odometer = "12,480 mi", service = 300).detailLine(metric = true),
        )
    }
}

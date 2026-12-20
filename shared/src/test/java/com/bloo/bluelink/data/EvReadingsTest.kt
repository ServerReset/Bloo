package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The EV readings the Canada and Kia US parsers build alike ([electricRange],
 * [remainingChargeTime]): Canada converts km to miles on the way in, Kia's values are miles
 * already, and both rely on "no reading" becoming an empty list / null rather than a zero.
 */
class EvReadingsTest {

    @Test fun electricRangeIsEmptyWithoutARangeReading() {
        assertTrue(electricRange(null).isEmpty())
        assertTrue(electricRange(Json.parseToJsonElement("{}")).isEmpty())
        assertTrue(electricRange(Json.parseToJsonElement("{\"unit\":2}")).isEmpty())
        assertTrue(electricRange(Json.parseToJsonElement("{\"value\":\"soon\",\"unit\":2}")).isEmpty())
    }

    @Test fun electricRangeCarriesValueAndUnitAsOneReading() {
        val range = Json.parseToJsonElement("{\"value\":263.4,\"unit\":2}")
        assertEquals(
            listOf(DrvDistance(RangeByFuel(Dte(value = 263.4, unit = 2)))),
            electricRange(range),
        )
    }

    @Test fun electricRangeAppliesTheCallersUnitConversion() {
        val range = Json.parseToJsonElement("{\"value\":160.9344,\"unit\":1}")
        assertEquals(
            listOf(DrvDistance(RangeByFuel(Dte(value = 100.0, unit = 1)))),
            electricRange(range, toMiles = { it.kmToMi() }),
        )
        // No unit reported: the value still lands, with a null unit code.
        val noUnit = Json.parseToJsonElement("{\"value\":42.0}")
        assertEquals(
            listOf(DrvDistance(RangeByFuel(Dte(value = 42.0, unit = null)))),
            electricRange(noUnit),
        )
    }

    @Test fun remainingChargeTimeIsNullWhenTheCarReportsNoneOfIt() {
        assertNull(remainingChargeTime(atc = null, etc1 = null, etc3 = null))
    }

    @Test fun remainingChargeTimeMapsEachEstimateToItsOwnField() {
        assertEquals(
            RemainTime2(atc = TimeValue(30.0, 1), etc1 = null, etc3 = null),
            remainingChargeTime(atc = 30.0, etc1 = null, etc3 = null),
        )
        assertEquals(
            RemainTime2(atc = TimeValue(1.0, 1), etc1 = TimeValue(2.0, 1), etc3 = TimeValue(3.0, 1)),
            remainingChargeTime(atc = 1.0, etc1 = 2.0, etc3 = 3.0),
        )
        // A lone AC/DC estimate still counts as a reading (not all-or-nothing).
        assertEquals(
            RemainTime2(atc = null, etc1 = TimeValue(2.0, 1), etc3 = null),
            remainingChargeTime(atc = null, etc1 = 2.0, etc3 = null),
        )
    }
}

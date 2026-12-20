package com.bloo.bluelink.data

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * [SummaryCache] and [AccountVehicle.toVehicle]: the per-brand account-car cache Canada and EU
 * share. A cache hit must not fetch (the APIs are rate-limited), a miss fetches once, and a car
 * the account does not list is an exception, not a placeholder.
 */
class SummaryCacheTest {

    private data class FakeCar(
        override val vin: String,
        override val id: String = "id-$vin",
        override val name: String = "Car $vin",
        override val model: String = "Model $vin",
        override val isEv: Boolean = true,
        override val colour: String? = null,
        override val trim: String? = null,
    ) : AccountVehicle

    @Test fun requireHitsTheCacheWithoutFetching() = runBlocking {
        val cache = SummaryCache<FakeCar>()
        val car = FakeCar(vin = "V1")
        cache.refresh { listOf(car) }
        var fetches = 0
        assertSame(car, cache.require("V1") { fetches++; listOf(FakeCar(vin = "OTHER")) })
        assertEquals(0, fetches)
    }

    @Test fun requireFetchesOnceOnAMissAndFindsTheCar() = runBlocking {
        val cache = SummaryCache<FakeCar>()
        val car = FakeCar(vin = "V2")
        var fetches = 0
        assertSame(car, cache.require("V2") { fetches++; listOf(FakeCar(vin = "OTHER"), car) })
        assertEquals(1, fetches)
        // The refresh populated the cache: the next require for a listed car does not fetch.
        assertSame(car, cache.require("V2") { fetches++; emptyList() })
        assertEquals(1, fetches)
    }

    @Test fun requireThrowsWhenTheAccountDoesNotListTheCar() = runBlocking {
        val cache = SummaryCache<FakeCar>()
        var fetches = 0
        val e = assertFailsWith<BlueLinkException> {
            cache.require("GHOST") { fetches++; listOf(FakeCar(vin = "OTHER")) }
        }
        assertEquals("Car not found on this account", e.message)
        assertEquals(1, fetches)
    }

    @Test fun refreshReplacesStaleEntriesAndClearEmpties() = runBlocking {
        val cache = SummaryCache<FakeCar>()
        val a = FakeCar(vin = "A")
        val b = FakeCar(vin = "B")
        cache.refresh { listOf(a) }
        assertEquals(listOf(b), cache.refresh { listOf(b) })
        var fetches = 0
        // A is gone after the second refresh: requiring it fetches again (and fails).
        assertFailsWith<BlueLinkException> { cache.require("A") { fetches++; listOf(b) } }
        assertEquals(1, fetches)
        cache.clear()
        assertSame(b, cache.require("B") { fetches++; listOf(b) })
        assertEquals(2, fetches)
    }

    @Test fun aDuplicateVinInOneFetchKeepsTheLastEntry() = runBlocking {
        val cache = SummaryCache<FakeCar>()
        val first = FakeCar(vin = "V", name = "First")
        val last = FakeCar(vin = "V", name = "Last")
        val fetched = cache.refresh { listOf(first, last) }
        assertEquals(listOf(first, last), fetched, "the returned list is the fetch, duplicates included")
        assertSame(last, cache.require("V") { error("must not fetch") })
    }

    @Test fun toVehicleMapsIdentityAndLeavesGenerationBlank() {
        val account = FakeCar(vin = "V9", id = "reg-9", name = "Daisy", model = "IONIQ 5", isEv = true, colour = "Atlas White", trim = "Preferred")
        val vehicle = account.toVehicle(Brand.HYUNDAI)
        assertEquals("V9", vehicle.vin)
        assertEquals("reg-9", vehicle.regId)
        assertEquals("Daisy", vehicle.name)
        assertEquals("IONIQ 5", vehicle.model)
        assertEquals("", vehicle.generation, "Canada/EU cars are all modern head units: no generation applies")
        assertEquals("H", vehicle.brandIndicator)
        assertEquals(true, vehicle.isEv)
        assertEquals("Atlas White", vehicle.colour)
        assertEquals("Preferred", vehicle.trim)
    }

    @Test fun toVehicleDefaultsColourAndTrimToNull() {
        val vehicle = FakeCar(vin = "V9").toVehicle(Brand.KIA)
        assertNull(vehicle.colour)
        assertNull(vehicle.trim)
        assertEquals("K", vehicle.brandIndicator)
    }
}

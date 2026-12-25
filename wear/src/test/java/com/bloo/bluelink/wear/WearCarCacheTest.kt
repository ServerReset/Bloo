package com.bloo.bluelink.wear

import com.bloo.bluelink.data.VehicleSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The watch's one copy of the cars: older updates never overwrite newer ones. */
class WearCarCacheTest {
    private fun car(vin: String = "V", percent: Int? = 50, fetchedAt: Long = 100L) =
        VehicleSnapshot(vin = vin, name = "Car", model = "M", isEv = true, percent = percent, fetchedAt = fetchedAt)

    private val cache = WearCarCache()
    private val cars get() = cache.state.value.cars

    @Test fun `a push sent before the last one applied is dropped`() {
        cache.push(listOf(car(percent = 60)), "V", sentAtMs = 20)
        assertNull(cache.push(listOf(car(percent = 10, fetchedAt = 999)), "V", sentAtMs = 10))
        assertEquals(60, cars.single().percent)
    }

    @Test fun `a newer push carrying an older reading keeps the newer reading`() {
        cache.local(listOf(car(percent = 80, fetchedAt = 200)))
        cache.push(listOf(car(percent = 40, fetchedAt = 100).copy(name = "Renamed")), "V", sentAtMs = 1)
        assertEquals(80, cars.single().percent)
        assertEquals(200, cars.single().fetchedAt)
        assertEquals("Renamed", cars.single().name)
    }

    @Test fun `the newest push says which cars there are`() {
        cache.push(listOf(car("A"), car("B")), "A", sentAtMs = 1)
        cache.push(listOf(car("B")), "B", sentAtMs = 2)
        assertEquals(listOf("B"), cars.map { it.vin })
        cache.push(emptyList(), null, sentAtMs = 3)
        assertEquals(emptyList(), cars)
        cache.seed(listOf(car("A")))
        assertEquals(emptyList(), cars, "the store must not bring back a removed car")
    }

    @Test fun `stored cars seed an empty cache and hold against an older push`() {
        cache.seed(listOf(car(percent = 70, fetchedAt = 300)))
        assertEquals(false, cache.state.value.connected)
        val change = cache.push(listOf(car(percent = 20, fetchedAt = 100)), "V", sentAtMs = 5)!!
        assertEquals(70, change.before.cars.single().percent)
        assertEquals(70, change.after.cars.single().percent)
    }

    @Test fun `the version rises only when something changes, and local reads keep the phone's selection`() {
        cache.push(listOf(car()), "V", sentAtMs = 1)
        val v = cache.state.value.version
        cache.push(listOf(car()), "V", sentAtMs = 2)
        assertEquals(v, cache.state.value.version)
        cache.local(listOf(car(percent = 51, fetchedAt = 101)))
        assertEquals(v + 1, cache.state.value.version)
        assertEquals("V", cache.state.value.selectedVin)
    }

    @Test fun `old readings are marked stale`() {
        val now = 10 * 3_600_000L
        cache.seed(listOf(car("OLD", fetchedAt = now - 3_600_000L), car("NEW", fetchedAt = now - 60_000L)))
        val ui = cache.state.value.toUi(now)
        assertEquals(setOf("OLD"), ui.staleVins)
        assertTrue(ui.cars.size == 2)
    }
}

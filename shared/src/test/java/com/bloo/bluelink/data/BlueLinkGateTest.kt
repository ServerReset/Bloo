package com.bloo.bluelink.data

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * [lastKnownStatus]: the background read under the account lock that must never wake the car
 * (refresh = false) and never throw into a widget/worker caller (failure is null).
 */
class BlueLinkGateTest {

    private val car = Vehicle(
        vin = "V1", regId = "r1", name = "Car", model = "EV6",
        generation = "5", brandIndicator = "K", isEv = true,
    )

    private class FakeRepository(
        var statusResult: VehicleStatus? = null,
        var statusError: Throwable? = null,
    ) : VehicleRepository {
        var statusCalls = 0
        var lastRefresh: Boolean? = null
        var lastVehicle: Vehicle? = null

        override suspend fun status(v: Vehicle, refresh: Boolean): VehicleStatus? {
            statusCalls++
            lastVehicle = v
            lastRefresh = refresh
            statusError?.let { throw it }
            return statusResult
        }

        override suspend fun logout() = error("unused")
        override suspend fun vehicles(): List<Vehicle> = error("unused")
        override suspend fun location(v: Vehicle): GeoLocation? = error("unused")
        override suspend fun lock(v: Vehicle) = error("unused")
        override suspend fun unlock(v: Vehicle) = error("unused")
        override suspend fun startClimate(v: Vehicle, req: ClimateRequest) = error("unused")
        override suspend fun stopClimate(v: Vehicle) = error("unused")
        override suspend fun setChargeTargets(v: Vehicle, acPercent: Int, dcPercent: Int) = error("unused")
        override suspend fun startCharge(v: Vehicle) = error("unused")
        override suspend fun stopCharge(v: Vehicle) = error("unused")
    }

    @Test fun lastKnownStatusReturnsTheStatusWithoutRefreshing() = runBlocking {
        val status = VehicleStatus(dateTime = "20261129120000")
        val repo = FakeRepository(statusResult = status)
        assertSame(status, repo.lastKnownStatus(car))
        assertEquals(1, repo.statusCalls)
        assertEquals(false, repo.lastRefresh, "a background read must not wake the car")
        assertSame(car, repo.lastVehicle)
    }

    @Test fun lastKnownStatusIsNullWhenThereIsNoStatusOrTheReadFails() = runBlocking {
        assertNull(FakeRepository(statusResult = null).lastKnownStatus(car))
        val failing = FakeRepository(statusError = BlueLinkException("boom", code = 500))
        assertNull(failing.lastKnownStatus(car))
        assertEquals(false, failing.lastRefresh)
    }
}

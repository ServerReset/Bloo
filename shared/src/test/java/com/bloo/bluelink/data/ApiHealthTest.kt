package com.bloo.bluelink.data

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import okhttp3.logging.HttpLoggingInterceptor

/** The report's network summary: one line per host and outcome, most frequent first. */
class ApiHealthTest {
    @AfterTest fun clean() = ApiHealth.clear()

    @Test fun `counts aggregate per host and outcome, most frequent first`() {
        ApiHealth.clear()
        ApiHealth.record("api.owners.kia.com", "200")
        ApiHealth.record("api.owners.kia.com", "200")
        ApiHealth.record("api.owners.kia.com", "500")
        ApiHealth.record("api.telematics.hyundaiusa.com", "UnknownHostException")
        assertEquals(
            listOf(
                "api.owners.kia.com 200 x2",
                "api.owners.kia.com 500 x1",
                "api.telematics.hyundaiusa.com UnknownHostException x1",
            ),
            ApiHealth.lines(),
        )
    }

    @Test fun `nothing recorded is nothing to say`() {
        ApiHealth.clear()
        assertEquals(emptyList(), ApiHealth.lines())
        assertEquals(emptyList(), ApiHealth.timingLines())
    }

    @Test fun `timings aggregate per host - calls, average and worst`() {
        ApiHealth.clear()
        ApiHealth.record("api.owners.kia.com", "200", ms = 300)
        ApiHealth.record("api.owners.kia.com", "200", ms = 500)
        ApiHealth.record("api.owners.kia.com", "500", ms = 1000)
        ApiHealth.record("api.telematics.hyundaiusa.com", "200", ms = 40)
        assertEquals(
            listOf(
                "api.owners.kia.com: 3 call(s), avg 600ms, max 1000ms",
                "api.telematics.hyundaiusa.com: 1 call(s), avg 40ms, max 40ms",
            ),
            ApiHealth.timingLines(),
        )
        // The outcome counts are separate from the timings and unchanged by them.
        assertEquals(3, ApiHealth.lines().size)
    }

    @Test fun `the counter is installed on the one client, ahead of the log interceptor`() {
        val chain = ApiHttp.client.interceptors
        val health = chain.indexOfFirst { it === ApiHealth.interceptor }
        assertTrue(health >= 0, "the health counter must be installed")
        // Ahead of the log interceptor: application interceptors run in order, so the counter wraps
        // the logging one and sees every call's outcome -- the code, or the failure.
        assertTrue(chain[health + 1] is HttpLoggingInterceptor, "expected the log interceptor right after the counter")
    }
}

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

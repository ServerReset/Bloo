package com.bloo.bluelink.data

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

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
}

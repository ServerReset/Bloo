package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals

/** A hung call must be bounded: while it runs it holds the account-wide command gate. */
class ApiHttpTimeoutsTest {
    @Test fun `every call has a whole-call cap, and side calls a shorter one`() {
        assertEquals(ApiHttp.CALL_TIMEOUT_SECONDS * 1000, ApiHttp.client.callTimeoutMillis.toLong())
        assertEquals(30_000, ApiHttp.shortTimeoutClient().callTimeoutMillis, "weather and updates stay short")
        // Per-operation timeouts stay as they were: the cap is the addition, not a replacement.
        assertEquals(30_000, ApiHttp.client.connectTimeoutMillis)
        assertEquals(60_000, ApiHttp.client.readTimeoutMillis)
    }
}

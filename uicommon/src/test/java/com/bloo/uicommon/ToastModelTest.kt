package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** How long a toast stays up: errors linger, everything is capped so a long message never parks on screen. */
class ToastModelTest {
    @Test fun `an error stays longer than the same info message`() {
        val message = "Could not reach the car"
        assertTrue(toastDurationMs(message, ToastKind.ERROR) > toastDurationMs(message, ToastKind.INFO))
    }

    @Test fun `longer messages stay longer, up to the cap`() {
        val short = toastDurationMs("ok", ToastKind.INFO)
        val long = toastDurationMs("a".repeat(40), ToastKind.INFO)
        assertTrue(long > short)
        assertEquals(6_500L, toastDurationMs("a".repeat(500), ToastKind.INFO))
        assertEquals(10_000L, toastDurationMs("a".repeat(500), ToastKind.ERROR))
    }

    @Test fun `the base duration is the floor`() {
        assertEquals(3_500L, toastDurationMs("", ToastKind.SUCCESS))
        assertEquals(5_500L, toastDurationMs("", ToastKind.ERROR))
    }
}

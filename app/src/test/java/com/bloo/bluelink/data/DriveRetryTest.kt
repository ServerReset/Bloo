package com.bloo.bluelink.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * The Drive read resilience rules: [rethrowUnlessTimeout] lets a caller's cancellation through
 * but treats our own timeout as an ordinary failure, and [driveRetry] retries exactly once —
 * on a real failure or our timeout, never on the caller being cancelled.
 */
class DriveRetryTest {

    private suspend fun timeoutFailure(): TimeoutCancellationException = try {
        withTimeout(1) { delay(10_000) }
        error("unreachable: withTimeout must have thrown")
    } catch (e: TimeoutCancellationException) {
        e
    }

    @Test fun rethrowUnlessTimeoutOnlyRethrowsPlainCancellation() = runBlocking {
        val plain = CancellationException("caller gone")
        assertFailsWith<CancellationException> { rethrowUnlessTimeout(plain) }
        // Our own timeout is a failure to report, not a cancellation to propagate.
        rethrowUnlessTimeout(timeoutFailure())
        // Anything else is the catch-all caller's business, not this helper's.
        rethrowUnlessTimeout(RuntimeException("boom"))
    }

    @Test fun driveRetryReturnsAFirstSuccessUntouched() = runBlocking {
        var calls = 0
        assertEquals("ok", driveRetry { calls++; "ok" })
        assertEquals(1, calls)
    }

    @Test fun driveRetryRetriesOnceAfterARealFailure() = runBlocking {
        var calls = 0
        val out = driveRetry {
            calls++
            if (calls == 1) throw RuntimeException("blip")
            "ok"
        }
        assertEquals("ok", out)
        assertEquals(2, calls)
    }

    @Test fun driveRetryRetriesOnceAfterOurTimeout() = runBlocking {
        val timeout = timeoutFailure()
        var calls = 0
        val out = driveRetry {
            calls++
            if (calls == 1) throw timeout
            "ok"
        }
        assertEquals("ok", out)
        assertEquals(2, calls)
    }

    @Test fun driveRetryPropagatesTheSecondFailure() = runBlocking {
        var calls = 0
        assertFailsWith<RuntimeException> {
            driveRetry { calls++; throw RuntimeException("still down") }
        }
        assertEquals(2, calls)
    }

    @Test fun driveRetryNeverRetriesACallerCancellation() = runBlocking {
        var calls = 0
        assertFailsWith<CancellationException> {
            driveRetry { calls++; throw CancellationException("caller gone") }
        }
        assertEquals(1, calls)
    }

    @Test fun driveRetryDoesNotRetryErrors() = runBlocking {
        var calls = 0
        assertFailsWith<AssertionError> {
            driveRetry { calls++; throw AssertionError("boom") }
        }
        assertEquals(1, calls)
    }
}

package com.bloo.bluelink

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Pins the cancellation contract every catch-all around suspending work relies on: cancellation is control flow, not a failure. */
class CoroutinesTest {
    @Test
    fun rethrowIfCancellationStaysCancelled() {
        val cancelled = CancellationException("caller gone")
        val thrown = assertFailsWith<CancellationException> { rethrowIfCancellation(cancelled) }
        assertSame(cancelled, thrown)
    }

    @Test
    fun rethrowIfCancellationLetsRealFailuresThrough() {
        val failure = IOException("drive hiccup")
        // Not thrown: the caller's own catch-all handles it.
        rethrowIfCancellation(failure)
        assertEquals("drive hiccup", failure.message)
    }

    @Test
    fun suspendRunCatchingKeepsTheCallerCancelled() {
        assertFailsWith<CancellationException> {
            suspendRunCatching<Unit> { throw CancellationException("caller gone") }
        }
    }

    @Test
    fun suspendRunCatchingTreatsItsOwnTimeoutAsFailure() = runBlocking {
        // A block's own timeout is an ordinary failure the caller reports, not the caller being cancelled.
        val result = suspendRunCatching<Unit> { withTimeout(1) { delay(10_000) } }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is TimeoutCancellationException)
    }

    @Test
    fun suspendRunCatchingCapturesRealFailures() {
        val result = suspendRunCatching<Unit> { throw IOException("offline") }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IOException)
    }
}

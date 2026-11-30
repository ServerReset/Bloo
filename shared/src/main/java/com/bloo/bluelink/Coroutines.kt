package com.bloo.bluelink

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * A detached scope for work that must outlive its caller: an app-scoped object's own coroutines, or
 * a service/receiver callback that returns immediately. SupervisorJob so one failed child never
 * cancels its siblings, Dispatchers.IO so blocking work never runs on the main thread.
 */
fun ioScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** The first line of every `catch (e: Exception)` around suspending work: cancellation is control flow, so rethrow it. */
fun rethrowIfCancellation(e: Throwable) {
    if (e is CancellationException) throw e
}

/**
 * [runCatching] for suspending work that rethrows the caller's cancellation, so a stopped worker stops. The block's own
 * timeout stays an ordinary failure.
 */
inline fun <T> suspendRunCatching(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: Throwable) {
    if (e is CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
    Result.failure(e)
}

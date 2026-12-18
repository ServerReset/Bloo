package com.bloo.uicommon

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AwaitIdleTest {
    @Test
    fun noPagerAndAlreadyIdleReturnAtOnce() = runBlocking {
        val none: State<Boolean>? = null
        withTimeout(1_000) { none.awaitIdle() }
        withTimeout(1_000) { mutableStateOf(true).awaitIdle() }
    }

    @Test
    fun waitsUntilThePagerSettles() = runBlocking {
        val idle = mutableStateOf(false)
        val waiting = async { idle.awaitIdle() }
        delay(50)
        assertTrue(!waiting.isCompleted, "still moving: the wait holds")
        idle.value = true
        Snapshot.sendApplyNotifications()
        withTimeout(1_000) { waiting.await() }
    }

    @Test
    fun aPagerThatNeverSettlesTimesOutForTheCaller(): Unit = runBlocking {
        assertFailsWith<TimeoutCancellationException> {
            runBlocking { withTimeout(100) { mutableStateOf(false).awaitIdle() } }
        }
    }
}

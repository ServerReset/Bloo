package com.bloo.bluelink.wear

import com.bloo.bluelink.data.CarCommandResult
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.CommandFailure
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.WatchCommandRequest
import com.bloo.bluelink.data.WatchCommandResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking

/** [WearCommandRunner] against a fake link: each way a command can end, and that nothing is sent twice or left pending. */
class WearCommandsTest {

    private class FakeLink(
        var local: CarCommandResult? = null,
        var sends: Boolean = true,
        /** The car's lock state before the command, and what it reports when read again (null = unknown). */
        var lockedBefore: Boolean? = false,
        var lockedAfter: Boolean? = null,
    ) : CommandLink {
        val sent = mutableListOf<WatchCommandRequest>()
        var ranHere = 0
        var reads = 0
        override suspend fun onWatch(vin: String, action: String, climate: ClimateRequest?) = local?.also { ranHere++ }
        override suspend fun toPhone(request: WatchCommandRequest): Boolean {
            sent += request
            return sends
        }
        override suspend fun stateOf(vin: String) = VehicleSnapshot(vin = vin, name = "Car", model = "IONIQ 5", isEv = true, locked = lockedBefore)
        override suspend fun rereadState(vin: String): VehicleSnapshot {
            reads++
            return VehicleSnapshot(vin = vin, name = "Car", model = "IONIQ 5", isEv = true, locked = lockedAfter)
        }
    }

    // Short waits so the tests stay quick; the app uses the real ones.
    private val runner = WearCommandRunner(confirmTimeoutMs = 20, confirmStepMs = 5)

    private fun answer(request: WatchCommandRequest, ok: Boolean, id: String = request.requestId) =
        WatchCommandResult(id, request.command.vin, request.command.action, ok)

    @Test fun theWatchsOwnRunIsConfirmedOnlyWhenTheCarShowsIt() = runBlocking {
        val link = FakeLink(local = CarCommandResult("V", "lock", ok = true), lockedAfter = true)
        assertEquals(CommandOutcome.CONFIRMED, runner.run("V", "lock", link))
        assertEquals(true, runner.lastResult.value?.ok)
        link.local = CarCommandResult("V", "lock", ok = false, message = "boom")
        assertEquals(CommandOutcome.FAILED, runner.run("V", "lock", link))
        assertEquals("boom", runner.lastResult.value?.message)
        assertEquals(emptyList<WatchCommandRequest>(), link.sent)
        assertEquals(emptySet(), runner.pending.value)
    }

    @Test fun anAcceptedCommandTheCarNeverShowsIsNotAnnouncedAsDone() = runBlocking {
        // The car accepts the lock, but its state stays unlocked: the watch must say so, and must not say it worked.
        val link = FakeLink(local = CarCommandResult("V", "lock", ok = true), lockedAfter = false)
        assertEquals(CommandOutcome.FAILED, runner.run("V", "lock", link))
        assertEquals(false, runner.lastResult.value?.ok)
        assertEquals("Sent, but the car still shows it as it was.", runner.lastResult.value?.message)
        assertTrue(link.reads > 1)
        assertEquals(emptySet(), runner.pending.value)
    }

    @Test fun aCommandWithNoStateToReadIsNeverClaimedAsDone() = runBlocking {
        val link = FakeLink(local = CarCommandResult("V", "horn", ok = true))
        assertEquals(CommandOutcome.UNVERIFIED, runner.run("V", "horn", link))
        assertEquals(false, runner.lastResult.value?.ok)
    }

    @Test fun aRefusedRepeatIsNotAnnounced() = runBlocking {
        val link = FakeLink(local = CarCommandResult("V", "lock", ok = false, refused = true))
        assertEquals(CommandOutcome.DUPLICATE, runner.run("V", "lock", link))
        assertNull(runner.lastResult.value)
    }

    @Test fun aPhoneRunStaysPendingUntilItsOwnAnswerAndIsSentOnce() = runBlocking {
        val link = FakeLink(lockedAfter = true)
        val first = async(start = CoroutineStart.UNDISPATCHED) { runner.run("V", "lock", link) }
        assertEquals(setOf("V:lock"), runner.pending.value)
        assertEquals(CommandOutcome.DUPLICATE, runner.run("V", "lock", link))
        assertEquals(1, link.sent.size)
        // An earlier send's answer for the same car and action is shown, but does not resolve this one.
        runner.receive(answer(link.sent[0], ok = false, id = "earlier"))
        assertEquals(setOf("V:lock"), runner.pending.value)
        runner.receive(answer(link.sent[0], ok = true))
        assertEquals(CommandOutcome.CONFIRMED, first.await())
        assertEquals(emptySet(), runner.pending.value)
    }

    @Test fun silenceTimesOutAndALateAnswerStillShows() = runBlocking {
        val link = FakeLink()
        assertEquals(CommandOutcome.TIMED_OUT, runner.run("V", "lock", link, timeoutMs = 10))
        assertEquals(CommandFailure.NO_ANSWER.sentence, runner.lastResult.value?.message)
        assertEquals(emptySet(), runner.pending.value)
        runner.receive(answer(link.sent[0], ok = true))
        assertEquals(true, runner.lastResult.value?.ok)
    }

    @Test fun aCommandThatCannotBeSentFailsAtOnce() = runBlocking {
        assertEquals(CommandOutcome.FAILED, runner.run("V", "lock", FakeLink(sends = false)))
        assertEquals(false, runner.lastResult.value?.ok)
        assertEquals(emptySet(), runner.pending.value)
    }

    @Test fun aRefreshIsNeverAnnounced() = runBlocking {
        runner.run("", "refresh", FakeLink(), timeoutMs = 10)
        assertNull(runner.lastResult.value)
    }
}

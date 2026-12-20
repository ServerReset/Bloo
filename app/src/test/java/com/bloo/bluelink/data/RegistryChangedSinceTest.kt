package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * [registryChangedSince]: whether the shared device registry has a real change to write —
 * this device's entry changed beyond its last-seen stamp, its five-minute heartbeat fell due,
 * or another device's entry changed. Pure by design; pinned here at each trigger and at the
 * heartbeat boundary.
 */
class RegistryChangedSinceTest {

    private val now = 1_000_000L
    private val self = SyncMerge.SyncDevice(id = "me", name = "Phone", lastSeenMs = now)
    private val other = SyncMerge.SyncDevice(id = "watch", name = "Watch", lastSeenMs = now - 60_000)

    private fun changed(remote: List<SyncMerge.SyncDevice>, outcome: List<SyncMerge.SyncDevice>) =
        registryChangedSince(remote, outcome, self, now)

    @Test fun nothingChangedAndHeartbeatNotDue() {
        val remote = listOf(self.copy(lastSeenMs = now - 60_000), other)
        assertFalse(changed(remote, remote))
    }

    @Test fun myEntryMissingFromRemoteIsAChange() {
        assertTrue(changed(listOf(other), listOf(other, self)))
    }

    @Test fun myEntryChangedBeyondItsStampIsAChange() {
        val remote = listOf(self.copy(name = "Renamed phone", lastSeenMs = now - 60_000), other)
        assertTrue(changed(remote, remote))
        // A stamp-only difference is not a change by itself.
        val stampOnly = listOf(self.copy(lastSeenMs = now - 120_000), other)
        assertFalse(changed(stampOnly, stampOnly))
    }

    @Test fun heartbeatFallsDueAtFiveMinutes() {
        val justDue = listOf(self.copy(lastSeenMs = now - REGISTRY_HEARTBEAT_MS), other)
        assertTrue(changed(justDue, justDue))
        val notYet = listOf(self.copy(lastSeenMs = now - REGISTRY_HEARTBEAT_MS + 1), other)
        assertFalse(changed(notYet, notYet))
    }

    @Test fun anotherDevicesChangeIsAChange() {
        val remote = listOf(self.copy(lastSeenMs = now - 60_000), other)
        val outcome = listOf(self.copy(lastSeenMs = now - 60_000), other.copy(name = "Watch 2"))
        assertTrue(changed(remote, outcome))
        val extra = remote + SyncMerge.SyncDevice(id = "tablet", name = "Tablet", lastSeenMs = now)
        assertTrue(changed(remote, extra))
    }

    @Test fun myOutcomeEntryDoesNotCountAsAnotherDevice() {
        // The outcome's copy of self may carry a fresh stamp; self is compared with remote, not outcome.
        val remote = listOf(self.copy(lastSeenMs = now - 60_000), other)
        val outcome = listOf(self, other)
        assertFalse(changed(remote, outcome))
    }
}

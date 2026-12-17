package com.bloo.bluelink.work

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** A re-fired alarm must join the work already running, not start a second car call. */
class ScheduledCommandWorkerTest {
    @Test fun `one work name per car and command`() {
        assertEquals(ScheduledCommandWorker.workName("V", "LOCK"), ScheduledCommandWorker.workName("V", "LOCK"))
        assertNotEquals(ScheduledCommandWorker.workName("V", "LOCK"), ScheduledCommandWorker.workName("V", "CLIMATE"))
        assertNotEquals(ScheduledCommandWorker.workName("V", "LOCK"), ScheduledCommandWorker.workName("W", "LOCK"))
    }
}

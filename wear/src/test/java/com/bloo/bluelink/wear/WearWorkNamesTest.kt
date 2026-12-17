package com.bloo.bluelink.wear

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** A double tap of one notification button must be one command, and AutoLock one run. */
class WearWorkNamesTest {
    @Test fun `one work name per notification button`() {
        assertEquals(WearCommandWorker.workName(7, "LOCK"), WearCommandWorker.workName(7, "LOCK"))
        assertNotEquals(WearCommandWorker.workName(7, "LOCK"), WearCommandWorker.workName(8, "LOCK"))
        assertNotEquals(WearCommandWorker.workName(7, "LOCK"), WearCommandWorker.workName(7, "CLIMATE_ON"))
    }

    @Test fun `the autolock run has one name`() {
        assertEquals("bloo_wear_autolock", WearAutoLockWorker.NAME)
    }
}

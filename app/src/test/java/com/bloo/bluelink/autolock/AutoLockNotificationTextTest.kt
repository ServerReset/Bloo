package com.bloo.bluelink.autolock

import com.bloo.bluelink.ui.strings.StringsEn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the AutoLock notification says in each moment, so it never tells someone who has left that they are beside the car. */
class AutoLockNotificationTextTest {
    private fun text(grace: Int) = AutoLockNotification.texts("My Car", DetectionState.GRACE, grace, StringsEn)

    @Test fun aCountdownCountsDown() {
        assertEquals("Locking My Car in 5s", text(5).first)
    }

    @Test fun onlyTheBesideHoldSaysYouAreBesideIt() {
        assertTrue("beside" in text(BESIDE_HOLD).second)
        // A countdown that starts at 0 (a 0 s grace period, or the moment before the first tick) is someone who has left.
        assertFalse("beside" in text(0).second)
        assertEquals("Locking My Car", text(0).first)
    }
}

package com.bloo.bluelink.wear

import com.bloo.bluelink.data.WatchCommandResult
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which result answers a command: its own, and only a new one. */
class AnswersTest {
    private fun result(vin: String = "V", action: String = "lock") =
        WatchCommandResult(requestId = "r", vin = vin, action = action, ok = true)

    @Test fun `its own new result answers`() {
        assertTrue(WearCommands.answers(result(), before = null, vin = "V", action = "lock"))
    }

    @Test fun `another command for the same car does not`() {
        // The bug this pins: waiting for lock, a climate result for the same car arrived and cleared lock's pending.
        val before = result(action = "lock")
        assertFalse(WearCommands.answers(result(action = "climate"), before, vin = "V", action = "lock"))
    }

    @Test fun `another car, the same result again, or none do not answer`() {
        val r = result()
        assertFalse(WearCommands.answers(result(vin = "OTHER"), null, "V", "lock"), "another car")
        assertFalse(WearCommands.answers(r, before = r, "V", "lock"), "the same result is not new")
        assertFalse(WearCommands.answers(null, null, "V", "lock"), "no result")
    }
}

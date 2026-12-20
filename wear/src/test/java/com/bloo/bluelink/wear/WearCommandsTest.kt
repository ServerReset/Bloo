package com.bloo.bluelink.wear

import com.bloo.bluelink.data.WatchCommandResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * [WearCommands.answers]: whether a result on the shared flow is the answer to the command
 * just sent — new since it went out, and for this car and action. Another command's result (or
 * the previous command's, still sitting there) must never clear this command's pending state.
 */
class WearCommandsTest {

    private fun result(
        requestId: String = "r1", vin: String = "V1", action: String = "lock",
        ok: Boolean = true, message: String? = null,
    ) = WatchCommandResult(requestId = requestId, vin = vin, action = action, ok = ok, message = message)

    @Test fun aNewMatchingResultAnswers() {
        val previous = result(requestId = "r0", ok = false)
        assertTrue(WearCommands.answers(result(), previous, "V1", "lock"))
        assertTrue(WearCommands.answers(result(), null, "V1", "lock"))
    }

    @Test fun thePreviousResultStillSittingThereDoesNotAnswer() {
        val previous = result()
        assertFalse(WearCommands.answers(previous, previous, "V1", "lock"))
        // Equality, not identity: an equal copy of the old result is still the old result.
        assertFalse(WearCommands.answers(result(), previous.copy(), "V1", "lock"))
    }

    @Test fun anotherCarsOrActionsResultDoesNotAnswer() {
        val previous = result(requestId = "r0")
        assertFalse(WearCommands.answers(result(vin = "V2"), previous, "V1", "lock"))
        assertFalse(WearCommands.answers(result(action = "unlock"), previous, "V1", "lock"))
        assertFalse(WearCommands.answers(null, previous, "V1", "lock"))
    }

    @Test fun aDifferentOutcomeOfTheSameCommandDoesAnswer() {
        val previous = result(ok = true)
        assertTrue(WearCommands.answers(result(ok = false, message = "boom"), previous, "V1", "lock"))
        assertTrue(WearCommands.answers(result(requestId = "r2"), previous, "V1", "lock"))
    }

    @Test fun pendingKeysJoinVinAndAction() {
        assertEquals("V1:lock", WearCommands.key("V1", "lock"))
        assertEquals("V9:climate_on", WearCommands.key("V9", "climate_on"))
    }
}

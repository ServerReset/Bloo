package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The canonical failure sentences are data shared with the watch and the logs: each kind carries
 * exactly one sentence, and the lookup finds it (or honestly reports an unrelated message).
 */
class CommandFailureTest {

    @Test fun `each kind carries its canonical sentence`() {
        assertEquals("Already sending that", CommandFailure.ALREADY_SENDING.sentence)
        assertEquals(
            "No answer from the car. It may still have done it; refresh to check.",
            CommandFailure.NO_ANSWER.sentence,
        )
        assertEquals("Car not found", CommandFailure.CAR_NOT_FOUND.sentence)
        assertEquals("Unknown action", CommandFailure.UNKNOWN_ACTION.sentence)
        assertEquals("Couldn't refresh", CommandFailure.COULDNT_REFRESH.sentence)
    }

    @Test fun `every canonical sentence resolves to its kind`() {
        CommandFailure.entries.forEach { kind ->
            assertEquals(kind, commandFailureOf(kind.sentence))
        }
    }

    @Test fun `anything else is not a canonical failure`() {
        assertNull(commandFailureOf(null))
        assertNull(commandFailureOf(""))
        assertNull(commandFailureOf("Command failed"))
        assertNull(commandFailureOf("already sending that"))
    }
}

package com.bloo.bluelink.work

import com.bloo.bluelink.data.CarCommandResult
import com.bloo.bluelink.ui.strings.StringsEn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/** What an alert button's tap reports after it ran, and that a double tap is one command. */
class AlertActionWorkerTest {
    private fun result(ok: Boolean, message: String? = null, refused: Boolean = false) =
        CarCommandResult("V", "LOCK", ok = ok, message = message, refused = refused)

    @Test fun `a success says the command was sent`() {
        assertEquals("Lock sent" to "Bloo sent the command to your car.", alertConfirmation("Lock", result(ok = true), StringsEn))
    }

    @Test fun `a failure carries the car's own message`() {
        assertEquals("Lock failed" to "The car refused to lock.", alertConfirmation("Lock", result(ok = false, message = "The car refused to lock."), StringsEn))
    }

    @Test fun `a failure with no message falls back to try again`() {
        assertEquals("Lock failed" to "Couldn't reach the car. Try again from the app.", alertConfirmation("Lock", result(ok = false), StringsEn))
        assertEquals(
            "Lock failed" to "Couldn't reach the car. Try again from the app.",
            alertConfirmation("Lock", null, StringsEn),
            "an exception before any result still says something",
        )
    }

    @Test fun `a refused duplicate says nothing`() {
        assertNull(alertConfirmation("Lock", result(ok = false, refused = true), StringsEn), "the command already in flight is the one that reports")
    }

    @Test fun `a double tap of one button is one work item`() {
        assertEquals(AlertActionWorker.workName(7, "LOCK"), AlertActionWorker.workName(7, "LOCK"))
        assertNotEquals(AlertActionWorker.workName(7, "LOCK"), AlertActionWorker.workName(8, "LOCK"))
        assertNotEquals(AlertActionWorker.workName(7, "LOCK"), AlertActionWorker.workName(7, "HORN_AND_LIGHTS"))
    }
}

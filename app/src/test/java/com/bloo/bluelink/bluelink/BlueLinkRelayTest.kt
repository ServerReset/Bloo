package com.bloo.bluelink.bluelink

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which notifications are mirrored: only the official apps', only while the switch is on, never Bloo's own or a repeating summary. */
class BlueLinkRelayTest {
    private fun mirror(
        from: String = "com.stationdm.bluelink",
        on: Boolean = true,
        ongoing: Boolean = false,
        summary: Boolean = false,
        title: String? = "Climate is about to complete",
        text: String? = null,
    ) = BlueLinkRelay.shouldMirror(from, "com.bloo.bluelink", on, ongoing, summary, title, text)

    @Test fun anOfficialAppsAlertIsMirrored() {
        assertTrue(mirror())
        assertTrue(mirror(from = "com.hyundai.bluelink.eu"))
    }

    @Test fun everyKnownOfficialAppIsMirroredAcrossRegions() {
        listOf("com.stationdm.genesis", "com.myuvo.link", "com.genesis.oneapp.eu", "com.kia.oneapp.eu").forEach {
            assertTrue(mirror(from = it), it)
        }
    }

    @Test fun nothingIsMirroredWhileTheSwitchIsOff() = assertFalse(mirror(on = false))

    @Test fun otherAppsAreNeverMirrored() = assertFalse(mirror(from = "com.example.other"))

    @Test fun bloosOwnNotificationsAreNeverMirroredAgain() = assertFalse(mirror(from = "com.bloo.bluelink"))

    @Test fun standingNoticesAndSummariesAreSkipped() {
        assertFalse(mirror(ongoing = true))
        assertFalse(mirror(summary = true))
    }

    @Test fun anEmptyNotificationIsSkipped() = assertFalse(mirror(title = null, text = null))

    @Test fun theIdIsStableForOneNotificationAndInItsOwnRange() {
        assertEquals(BlueLinkRelay.notificationId("k1"), BlueLinkRelay.notificationId("k1"))
        assertEquals(0x44, BlueLinkRelay.notificationId("k1") ushr 16)
    }
}

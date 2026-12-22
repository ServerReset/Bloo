package com.bloo.bluelink.ui

import com.bloo.bluelink.data.Screen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a cross-device continuation reopens: the viewed car, and nothing before the garage. */
class ContinuationTest {
    @Test
    fun aGarageWithACarResumesAtThatCar() {
        assertEquals(carLink("ABC123"), continueUri(Screen.Garage, "ABC123"))
        // The URI is one the app itself opens: same route as a deep link.
        assertEquals(BlooLink.Car("ABC123"), parseBlooLink(continueUri(Screen.Garage, "ABC123")))
    }

    @Test
    fun nothingToResumeBeforeTheGarage() {
        assertNull(continueUri(Screen.Login, "ABC123"))
        assertNull(continueUri(Screen.Loading, null))
        assertNull(continueUri(Screen.Onboarding, "ABC123"))
    }

    @Test
    fun aGarageWithNoCarHasNoTarget() {
        assertNull(continueUri(Screen.Garage, null))
        assertNull(continueUri(Screen.Garage, "  "))
    }
}

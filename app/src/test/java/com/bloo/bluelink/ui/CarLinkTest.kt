package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** The car link the app shares must be one the app itself opens: round-trips through the deep-link parser. */
class CarLinkTest {
    @Test
    fun theSharedLinkIsTheVerifiedHttpsForm() {
        assertEquals("https://lordreset.duckdns.org/bloo/car/ABC123", carLink("ABC123"))
    }

    @Test
    fun aSharedCarLinkOpensTheSameCar() {
        assertEquals(BlooLink.Car("ABC123"), parseBlooLink(carLink("ABC123")))
    }

    @Test
    fun theLinkSurvivesTheSharedTextIntake() {
        val message = "Open my car: " + carLink("ABC123") + " see you there"
        assertEquals(BlooLink.Car("ABC123"), sharedTextLink(message))
    }
}

package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The car link the app shares: one the app itself opens on the right car, and one that tells nobody the VIN. */
class CarLinkTest {
    private val vin = "KM8KRDAF5PU123456"

    @Test
    fun theSharedLinkIsTheVerifiedHttpsFormWithoutTheVin() {
        val link = carLink(vin)
        assertTrue(Regex("https://lordreset\\.duckdns\\.org/bloo/car/[a-z2-7]{5}").matches(link), link)
        assertFalse(link.contains(vin, ignoreCase = true))
    }

    @Test
    fun theLinkOpensTheSameCarOnEveryDeviceAndNoOther() {
        val id = assertIs<BlooLink.Car>(parseBlooLink(carLink(vin))).id
        assertTrue(linkMeans(id, vin))
        assertTrue(linkMeans(id, vin.lowercase()), "the same car however its VIN is written")
        assertFalse(linkMeans(id, "KM8KRDAF5PU123457"))
    }

    @Test
    fun linksMadeBeforeStillOpen() {
        val old = assertIs<BlooLink.Car>(parseBlooLink("https://lordreset.duckdns.org/bloo/car/$vin"))
        assertTrue(linkMeans(old.id, vin))
    }

    @Test
    fun manyVinsShareAnIdSoItCannotBeTurnedBackIntoOne() {
        // 25 bits against the millions of serial numbers of a single model: collisions are the point.
        val ids = (0 until 60_000).map { carLinkId("KM8KRDAF5PU%06d".format(it)) }
        assertTrue(ids.toSet().size < ids.size)
    }

    @Test
    fun theLinkSurvivesTheSharedTextIntake() {
        val message = "Open my car: " + carLink(vin) + ". See you there"
        assertEquals(parseBlooLink(carLink(vin)), sharedTextLink(message))
    }
}

package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The bloo:// link parser: two routes, everything else rejected (see DeepLinks.kt). */
class DeepLinksTest {
    @Test fun carLinkParses() {
        assertEquals(BlooLink.Car("ABC123"), parseBlooLink("bloo://car/ABC123"))
    }

    @Test fun settingsLinkParses() {
        assertEquals(BlooLink.Settings, parseBlooLink("bloo://settings"))
        assertEquals(BlooLink.Settings, parseBlooLink("bloo://settings/"))
    }

    @Test fun schemeAndHostAreCaseInsensitive() {
        assertEquals(BlooLink.Car("ABC123"), parseBlooLink("BLOO://CAR/ABC123"))
    }

    @Test fun queryAndFragmentAreIgnored() {
        assertEquals(BlooLink.Car("ABC123"), parseBlooLink("bloo://car/ABC123?utm=x#top"))
        assertEquals(BlooLink.Settings, parseBlooLink("bloo://settings?from=widget"))
    }

    @Test fun nonLinksAreRejected() {
        assertNull(parseBlooLink(null))
        assertNull(parseBlooLink(""))
        assertNull(parseBlooLink("https://example.com/car/ABC123"))
        assertNull(parseBlooLink("bloo://"))
        assertNull(parseBlooLink("bloo://unknown/ABC123"))
    }

    @Test fun malformedCarLinksAreRejected() {
        assertNull(parseBlooLink("bloo://car"))
        assertNull(parseBlooLink("bloo://car/"))
        assertNull(parseBlooLink("bloo://car/ABC123/extra"))
        assertNull(parseBlooLink("bloo://settings/cars"))
    }
}

package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The bloo:// link parser: two routes, everything else rejected (see DeepLinks.kt). */
class DeepLinksTest {
    @Test fun appActionFeaturesRouteLikeLinks() {
        assertEquals(BlooLink.Settings, appActionLink("settings"))
        assertEquals(BlooLink.Settings, appActionLink(" settings "))
        assertEquals(BlooLink.Car("ABC123"), appActionLink("car/ABC123"))
        assertNull(appActionLink(null))
        assertNull(appActionLink(""))
        assertNull(appActionLink("car"))
        assertNull(appActionLink("something-else"))
    }

    @Test fun aSharedTextLinkIsFound() {
        assertEquals(BlooLink.Car("ABC123"), sharedTextLink("look https://lordreset.duckdns.org/bloo/car/ABC123 now"))
        assertEquals(BlooLink.Settings, sharedTextLink("bloo://settings"))
        assertEquals(BlooLink.Settings, sharedTextLink("open bloo://settings?utm=1 please"))
        assertEquals(BlooLink.Car("ABC123"), sharedTextLink("see (bloo://car/ABC123)."))
        assertNull(sharedTextLink("no link here"))
        assertNull(sharedTextLink(null))
        assertNull(sharedTextLink("https://example.com/bloo/settings"))
    }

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

    @Test fun httpsAppLinksParse() {
        assertEquals(BlooLink.Car("ABC123"), parseBlooLink("https://lordreset.duckdns.org/bloo/car/ABC123"))
        assertEquals(BlooLink.Settings, parseBlooLink("https://lordreset.duckdns.org/bloo/settings"))
        assertEquals(BlooLink.Settings, parseBlooLink("HTTPS://LORDRESET.DUCKDNS.ORG/bloo/settings"))
    }

    @Test fun lookalikeHttpsLinksAreRejected() {
        assertNull(parseBlooLink("https://example.com/bloo/settings"))
        assertNull(parseBlooLink("https://lordreset.duckdns.org/other/settings"))
        assertNull(parseBlooLink("https://lordreset.duckdns.org.evil.com/bloo/settings"))
        assertNull(parseBlooLink("http://lordreset.duckdns.org/bloo/settings"))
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

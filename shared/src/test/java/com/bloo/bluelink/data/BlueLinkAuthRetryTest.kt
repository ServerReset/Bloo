package com.bloo.bluelink.data

import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentHashMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The auth-retry rules every brand shares ([isUnauthorized], [withReauthOnce],
 * [controlTokenAuth]): renew once on the failures that mean "session expired", never loop,
 * never renew on an answer that is not about the session.
 */
class BlueLinkAuthRetryTest {

    private fun failure(code: Int?) = BlueLinkException("boom", code = code)

    // ---- isUnauthorized ----

    @Test fun unauthorizedIs401And403Only() {
        assertTrue(failure(401).isUnauthorized())
        assertTrue(failure(403).isUnauthorized())
        assertFalse(failure(500).isUnauthorized())
        assertFalse(failure(400).isUnauthorized())
        assertFalse(failure(null).isUnauthorized())
    }

    // ---- withReauthOnce ----

    @Test fun withReauthOnceReturnsTheFirstSuccessWithoutRenewing() = runBlocking {
        var renewals = 0
        val out = withReauthOnce(
            session = "s1",
            isAuthFailure = { it.isUnauthorized() },
            reauthenticate = { renewals++; "s2" },
            block = { "ok:$it" },
        )
        assertEquals("ok:s1", out)
        assertEquals(0, renewals)
    }

    @Test fun withReauthOnceRenewsOnceAndRetriesWithTheNewSession() = runBlocking {
        val seen = mutableListOf<String>()
        var renewedWith: BlueLinkException? = null
        val out = withReauthOnce(
            session = "s1",
            isAuthFailure = { it.isUnauthorized() },
            reauthenticate = { e -> renewedWith = e; "s2" },
            block = { s ->
                seen += s
                if (s == "s1") throw failure(401)
                "ok:$s"
            },
        )
        assertEquals("ok:s2", out)
        assertEquals(listOf("s1", "s2"), seen)
        assertEquals(401, renewedWith?.code)
    }

    @Test fun withReauthOnceDoesNotRenewOnNonAuthFailures() = runBlocking {
        var renewals = 0
        // An ordinary server error is not a session problem: propagate, never renew.
        assertFailsWith<BlueLinkException> {
            withReauthOnce<String, String>(
                session = "s1",
                isAuthFailure = { it.isUnauthorized() },
                reauthenticate = { renewals++; "s2" },
                block = { throw failure(500) },
            )
        }
        // Even a 401 propagates when the caller's predicate does not accept it.
        assertFailsWith<BlueLinkException> {
            withReauthOnce<String, String>(
                session = "s1",
                isAuthFailure = { false },
                reauthenticate = { renewals++; "s2" },
                block = { throw failure(401) },
            )
        }
        // And a non-BlueLink failure is never even asked about.
        assertFailsWith<IllegalStateException> {
            withReauthOnce<String, String>(
                session = "s1",
                isAuthFailure = { it.isUnauthorized() },
                reauthenticate = { renewals++; "s2" },
                block = { throw IllegalStateException("nope") },
            )
        }
        assertEquals(0, renewals)
    }

    @Test fun withReauthOnceRetriesExactlyOnce() = runBlocking {
        val seen = mutableListOf<String>()
        assertFailsWith<BlueLinkException> {
            withReauthOnce<String, String>(
                session = "s1",
                isAuthFailure = { it.isUnauthorized() },
                reauthenticate = { "s2" },
                block = { s -> seen += s; throw failure(401) },
            )
        }
        assertEquals(listOf("s1", "s2"), seen)
    }

    // ---- controlTokenAuth ----

    @Test fun controlTokenUsesTheCacheWithoutMinting() = runBlocking {
        val cache = ConcurrentHashMap<String, String>().apply { put("V1", "cached") }
        var mints = 0
        val out = controlTokenAuth(cache, "V1", mint = { mints++; "minted" }, block = { "ok:$it" })
        assertEquals("ok:cached", out)
        assertEquals(0, mints)
    }

    @Test fun controlTokenMintsAndCachesOnAMiss() = runBlocking {
        val cache = ConcurrentHashMap<String, String>()
        var mints = 0
        val out = controlTokenAuth(cache, "V1", mint = { mints++; "minted" }, block = { "ok:$it" })
        assertEquals("ok:minted", out)
        assertEquals(1, mints)
        assertEquals("minted", cache["V1"])
    }

    @Test fun controlTokenRemintsOnceWhenACachedTokenIsRejected() = runBlocking {
        val cache = ConcurrentHashMap<String, String>().apply { put("V1", "old") }
        val seen = mutableListOf<String>()
        var mints = 0
        val out = controlTokenAuth(
            cache, "V1",
            mint = { mints++; "fresh" },
            block = { token ->
                seen += token
                if (token == "old") throw failure(401)
                "ok:$token"
            },
        )
        assertEquals("ok:fresh", out)
        assertEquals(listOf("old", "fresh"), seen)
        assertEquals(1, mints)
        assertEquals("fresh", cache["V1"])
    }

    @Test fun controlTokenDoesNotLoopWhenAFreshTokenIsRejected() = runBlocking {
        val cache = ConcurrentHashMap<String, String>()
        val seen = mutableListOf<String>()
        var mints = 0
        assertFailsWith<BlueLinkException> {
            controlTokenAuth(cache, "V1", mint = { mints++; "minted" }, block = { token ->
                seen += token
                throw failure(401)
            })
        }
        // A token minted moments ago getting a 401 is not expiry: fail, do not mint again.
        assertEquals(listOf("minted"), seen)
        assertEquals(1, mints)
    }

    @Test fun controlTokenLeavesTheCacheAloneOnOtherFailures() = runBlocking {
        val cache = ConcurrentHashMap<String, String>().apply { put("V1", "cached") }
        var mints = 0
        assertFailsWith<BlueLinkException> {
            controlTokenAuth(cache, "V1", mint = { mints++; "minted" }, block = { throw failure(500) })
        }
        assertEquals(0, mints)
        assertEquals("cached", cache["V1"])
    }

    @Test fun controlTokenRetryFailurePropagatesAfterOneRemint() = runBlocking {
        val cache = ConcurrentHashMap<String, String>().apply { put("V1", "old") }
        val seen = mutableListOf<String>()
        var mints = 0
        assertFailsWith<BlueLinkException> {
            controlTokenAuth(cache, "V1", mint = { mints++; "fresh" }, block = { token ->
                seen += token
                throw failure(401)
            })
        }
        assertEquals(listOf("old", "fresh"), seen)
        assertEquals(1, mints)
        assertEquals("fresh", cache["V1"])
    }
}

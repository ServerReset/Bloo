package com.bloo.bluelink.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * Session handling every brand shares: a call failing on a dead session is retried once after renewal ([withReauthOnce]).
 * Renewal is one at a time per brand per process: with rotating refresh tokens (Kia, Canada, Europe), a racing second renewal
 * could spend an already-replaced token or trip the sign-in rate limit.
 */
abstract class SessionRepository<S : Any>(
    protected val store: SessionStore,
    protected val brand: Brand,
) : VehicleRepository {
    /** The stored session as this brand's own session type. */
    protected abstract fun SessionStore.Session.toSession(): S

    /** Whether [e], from a call made with [session], means the session has died and should be renewed, as this brand reports it. */
    protected abstract fun isSessionFailure(e: BlueLinkException, session: SessionStore.Session): Boolean

    /** A renewed session in place of the dead [stored] one; throws when it cannot be renewed. */
    protected abstract suspend fun renewSession(stored: SessionStore.Session, e: BlueLinkException): S

    /** Adopts [fresh], renewed by another call while this one waited; override to drop state bound to the old session. */
    protected open suspend fun adoptRenewedSession(fresh: SessionStore.Session): S = fresh.toSession()

    /** The stored session for a call. A brand that keeps the session in memory overrides this. */
    protected open suspend fun loadSession(): SessionStore.Session =
        store.load(brand) ?: throw BlueLinkException("Not logged in")

    /** Forgets whatever this repository keeps in memory. A brand with such a cache overrides it. */
    protected open fun clearCaches() {}

    override suspend fun logout() {
        clearCaches()
        store.clear(brand)
    }

    /** Runs [block] with the session; a dead one is renewed once and [block] runs again with the renewed one. */
    protected suspend fun <T> withSession(block: suspend (S) -> T): T {
        val stored = loadSession()
        return withReauthOnce(
            stored.toSession(),
            isAuthFailure = { isSessionFailure(it, stored) },
            reauthenticate = { e -> renewOnce(stored, e) },
            block = block,
        )
    }

    /** Renews [stored], one at a time per brand; a waiter finds it already replaced and adopts that instead. */
    private suspend fun renewOnce(stored: SessionStore.Session, e: BlueLinkException): S =
        renewLockFor(brand).withLock {
            val current = store.load(brand) ?: throw e
            if (current.accessToken != stored.accessToken) {
                AppLog.log("${brand.label}: session already renewed by another call; reusing it")
                adoptRenewedSession(current)
            } else {
                renewSession(stored, e)
            }
        }

    private companion object {
        private val renewLocks = ConcurrentHashMap<Brand, Mutex>()

        fun renewLockFor(brand: Brand): Mutex = renewLocks.getOrPut(brand) { Mutex() }
    }
}

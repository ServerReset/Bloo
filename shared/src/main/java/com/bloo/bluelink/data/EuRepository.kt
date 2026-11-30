package com.bloo.bluelink.data

import com.bloo.bluelink.rethrowIfCancellation
import com.bloo.bluelink.suspendRunCatching

/** [VehicleRepository] for Europe ([EuApi]); a dead session is refreshed, else renewed by replaying the password login (no OTP). */
class EuRepository(
    private val api: EuApi,
    store: SessionStore,
    brand: Brand,
    private val credentialStore: CredentialStore,
) : ControlledAccountRepository<EuSession, EuVehicleSummary>(store, brand) {

    // --- Sign-in -------------------------------------------------------------

    /** Europe sign-in: register the device (for its stable ccsp-device-id), sign in, and persist session + credentials. */
    suspend fun login(username: String, password: String, pin: String) {
        val deviceId = store.load(brand)?.deviceId ?: api.register()
        val session = api.login(username.trim(), password, deviceId, pin.ifBlank { null })
        save(session, username.trim(), pin)
    }

    private suspend fun save(session: EuSession, username: String, pin: String) {
        store.save(
            SessionStore.Session(
                accessToken = session.token, refreshToken = session.refresh, username = username,
                pin = pin, brand = brand, deviceId = session.deviceId, cci = session.cci,
            ),
        )
    }

    // --- Vehicles / status ---------------------------------------------------

    override suspend fun status(v: Vehicle, refresh: Boolean): VehicleStatus? = withSession { s ->
        api.status(s, summaryFor(s, v), refresh)
    }

    override suspend fun location(v: Vehicle): GeoLocation? = withSession { s ->
        api.location(s, summaryFor(s, v))
    }

    // --- Commands ------------------------------------------------------------

    override suspend fun lock(v: Vehicle) = withCommandAuth(v) { s, summary, token -> api.lock(s, summary, token) }

    override suspend fun unlock(v: Vehicle) = withCommandAuth(v) { s, summary, token -> api.unlock(s, summary, token) }

    override suspend fun startClimate(v: Vehicle, req: ClimateRequest) =
        withCommandAuth(v) { s, summary, token -> api.startClimate(s, summary, token, req) }

    override suspend fun stopClimate(v: Vehicle) =
        withCommandAuth(v) { s, summary, token -> api.stopClimate(s, summary, token) }

    // Charge targets use the access token, not the PIN control token.
    override suspend fun setChargeTargets(v: Vehicle, acPercent: Int, dcPercent: Int) = withSession { s ->
        api.setChargeTargets(s, summaryFor(s, v), acPercent, dcPercent)
    }

    override suspend fun startCharge(v: Vehicle) =
        withCommandAuth(v) { s, summary, token -> api.startCharge(s, summary, token) }

    override suspend fun stopCharge(v: Vehicle) =
        withCommandAuth(v) { s, summary, token -> api.stopCharge(s, summary, token) }

    // --- Brand plumbing ------------------------------------------------------

    override fun SessionStore.Session.toSession() =
        EuSession(
            accessToken, refreshToken, deviceId ?: EuApi.newDeviceId(), pin,
            // Keep the CCI set a refresh needs, or every expiry falls back to a full password sign-in.
            cci = cci,
        )

    override suspend fun fetchVehicles(s: EuSession): List<EuVehicleSummary> = api.vehicles(s)

    override suspend fun mintControlToken(s: EuSession, summary: EuVehicleSummary, pin: String): String =
        api.controlToken(s, pin)

    /** Only real expiry (EuApi maps it to 401) refreshes; a bare 403 or business error is terminal. */
    override fun isSessionFailure(e: BlueLinkException, session: SessionStore.Session): Boolean = e.code == 401

    /** Refreshes the token, falling back to a full re-login, and saves the result in place of the expired session. */
    override suspend fun renewSession(stored: SessionStore.Session, e: BlueLinkException): EuSession {
        AppLog.log("${brand.label} session expired; refreshing")
        val refreshed = suspendRunCatching { api.refresh(stored.toSession()) }.onFailure { rethrowIfCancellation(it) }.getOrNull()
        val session = refreshed ?: reLogin() ?: throw BlueLinkException(
            "Session expired - please sign out and sign in again", code = e.code,
        )
        save(session, stored.username, stored.pin)
        clearControlTokens()
        return session
    }

    /** Last-resort silent re-auth: replay the stored-credentials password login. */
    private suspend fun reLogin(): EuSession? {
        val creds = credentialStore.load(brand) ?: return null
        val deviceId = store.load(brand)?.deviceId ?: EuApi.newDeviceId()
        return suspendRunCatching {
            api.login(creds.email, creds.password, deviceId, creds.pin)
        }.onFailure { rethrowIfCancellation(it) }.getOrNull()
    }
}

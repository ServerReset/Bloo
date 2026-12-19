package com.bloo.bluelink.data

/** [VehicleRepository] for Kia US; sign-in may need a one-time code ([startLogin] / [sendOtp] / [verifyOtp]). */
class KiaRepository(
    private val api: KiaUsaApi,
    store: SessionStore,
    private val credentialStore: CredentialStore,
) : ControlledAccountRepository<KiaSession, KiaVehicleSummary>(store, Brand.KIA) {
    /** Device id carried between the password step and the OTP steps. */
    private var pendingDeviceId: String? = null

    // --- Sign-in (OTP) -----------------------------------------------------

    /** Step 1: username/password; [KiaAuth.LoggedIn] (saved) or [KiaAuth.OtpRequired] (then [sendOtp] and [verifyOtp]). */
    suspend fun startLogin(username: String, password: String, pin: String): KiaAuth {
        val deviceId = store.load(Brand.KIA)?.deviceId ?: ApiHttp.newDeviceId()
        pendingDeviceId = deviceId
        val rmtoken = store.load(Brand.KIA)?.refreshToken
        val auth = api.authUser(username, password, deviceId, rmtoken, pin.ifBlank { null })
        if (auth is KiaAuth.LoggedIn) save(auth.session, username, pin)
        return auth
    }

    /** Step 2a: deliver the one-time code ("EMAIL" or "SMS"). */
    suspend fun sendOtp(challenge: KiaAuth.OtpRequired, notifyType: String) {
        val deviceId = pendingDeviceId ?: ApiHttp.newDeviceId().also { pendingDeviceId = it }
        api.sendOtp(challenge.otpKey, notifyType, challenge.xid, deviceId)
    }

    /** Step 2b: verify the code, complete the login and save the session. */
    suspend fun verifyOtp(username: String, password: String, pin: String, code: String, challenge: KiaAuth.OtpRequired) {
        val deviceId = pendingDeviceId ?: ApiHttp.newDeviceId()
        val session = api.verifyOtpAndComplete(
            username, password, code, challenge.otpKey, challenge.xid, deviceId, pin.ifBlank { null },
        )
        save(session, username, pin)
        pendingDeviceId = null
    }

    // Stores the Kia session (sid + rmtoken + deviceId) as a generic Session; toKia() reverses it.
    private suspend fun save(session: KiaSession, username: String, pin: String) {
        store.save(
            SessionStore.Session.of(
                accessToken = session.token, refreshToken = session.refresh, deviceId = session.deviceId,
                username = username, pin = pin, brand = Brand.KIA,
            )
        )
    }

    // --- Vehicles / status ---------------------------------------------------

    // `refresh` wakes the car (forceRefresh) before reading; otherwise read the server's cache.
    override suspend fun status(v: Vehicle, refresh: Boolean): VehicleStatus? = withSession { s ->
        val summary = summaryFor(s, v)
        if (refresh) api.forceRefresh(s, summary)
        api.status(s, summary)
    }

    override suspend fun location(v: Vehicle): GeoLocation? = withSession { s ->
        // No separate location endpoint: GPS rides the cmm/gvi fetch.
        val coord = api.location(s, summaryFor(s, v))?.coord
        val lat = coord?.lat
        val lon = coord?.lon
        // Coord.lat/lon are nullable; a partial fix isn't a usable location.
        if (lat != null && lon != null) GeoLocation(lat, lon) else null
    }

    // --- Commands ------------------------------------------------------------

    override suspend fun lock(v: Vehicle) = withSession { s -> api.lock(s, summaryFor(s, v)) }

    override suspend fun unlock(v: Vehicle) = withSession { s -> api.unlock(s, summaryFor(s, v)) }

    override suspend fun startClimate(v: Vehicle, req: ClimateRequest) =
        withSession { s -> api.startClimate(s, summaryFor(s, v), req) }

    override suspend fun stopClimate(v: Vehicle) = withSession { s -> api.stopClimate(s, summaryFor(s, v)) }

    override suspend fun setChargeTargets(v: Vehicle, acPercent: Int, dcPercent: Int) =
        withSession { s -> api.setChargeTargets(s, summaryFor(s, v), acPercent, dcPercent) }

    override suspend fun startCharge(v: Vehicle) = withSession { s -> api.startCharge(s, summaryFor(s, v)) }

    override suspend fun stopCharge(v: Vehicle) = withSession { s -> api.stopCharge(s, summaryFor(s, v)) }

    // --- Plumbing --------------------------------------------------------

    // Kia exposes no head-unit generation, so it's blank; regId is the vinkey, not the id.
    override fun KiaVehicleSummary.asVehicle() = Vehicle(
        vin = id,
        regId = key,
        name = name,
        model = model,
        generation = generation.orEmpty(),
        brandIndicator = Brand.KIA.code,
        isEv = isEv,
        colour = colour,
        trim = trim,
        odometer = odometer,
        modelYear = year?.toString(),
    )

    override fun SessionStore.Session.toSession() =
        KiaSession(token = accessToken, refresh = refreshToken, deviceId = deviceId ?: ApiHttp.newDeviceId(), pin = pin)

    override suspend fun fetchVehicles(s: KiaSession): List<KiaVehicleSummary> = api.vehicles(s)

    /** A 401 or 403 means the Kia session has expired. */
    override fun isSessionFailure(e: BlueLinkException, session: SessionStore.Session): Boolean = e.isUnauthorized()

    /** Re-authenticates with the stored rmtoken, silently (no OTP), and refreshes the session-bound vinkeys before the retry. */
    override suspend fun renewSession(stored: SessionStore.Session, e: BlueLinkException): KiaSession {
        val creds = credentialStore.load(brand)
            ?: throw BlueLinkException("Kia session expired - please sign in again")
        AppLog.log("Kia session expired; re-authenticating with stored rmtoken")
        val auth = api.authUser(
            creds.email, creds.password, stored.deviceId ?: ApiHttp.newDeviceId(),
            stored.refreshToken, stored.pin.ifBlank { null },
        )
        if (auth !is KiaAuth.LoggedIn) {
            // The rmtoken itself expired; a fresh OTP round-trip is needed.
            throw BlueLinkException("Kia session expired - please sign out and sign in again")
        }
        save(auth.session, creds.email, stored.pin)
        val fresh = store.load(brand) ?: throw e
        // vinkeys are bound to the session, so refresh them before retrying.
        fetchSummaries(fresh.toSession())
        return fresh.toSession()
    }
}

package com.bloo.bluelink.data

import kotlinx.coroutines.delay
import com.bloo.bluelink.suspendRunCatching

/**
 * One signed-in brand's vehicle operations, however that brand's backend works underneath
 * (Hyundai/Genesis telematics, or Kia Connect via [KiaRepository]).
 */
interface VehicleRepository {
    suspend fun logout()
    suspend fun vehicles(): List<Vehicle>
    suspend fun status(v: Vehicle, refresh: Boolean): VehicleStatus?
    suspend fun location(v: Vehicle): GeoLocation?

    /** Recent EV trips; empty where the backend has no equivalent (Kia US). */
    suspend fun trips(v: Vehicle): List<EvTrip> = emptyList()
    suspend fun lock(v: Vehicle)
    suspend fun unlock(v: Vehicle)
    suspend fun startClimate(v: Vehicle, req: ClimateRequest)
    suspend fun stopClimate(v: Vehicle)
    suspend fun setChargeTargets(v: Vehicle, acPercent: Int, dcPercent: Int)
    suspend fun startCharge(v: Vehicle)
    suspend fun stopCharge(v: Vehicle)

    /** Asks the car for a set of surround-view photos, and returns once they are in. Brands without it say so. */
    suspend fun requestSurroundView(v: Vehicle): Unit = throw BlueLinkException("Surround view isn't available for this car")

    /** The car's most recent surround-view photos, newest first. Brands without it say so. */
    suspend fun lastSurroundView(v: Vehicle): List<SurroundCapture> = throw BlueLinkException("Surround view isn't available for this car")

    /** True where the backend supports [flashLights]/[hornAndLights] (Hyundai/Genesis US only). */
    val supportsHornLights: Boolean get() = false
    suspend fun flashLights(v: Vehicle) {}
    suspend fun hornAndLights(v: Vehicle) {}
}

/** One repository per brand for the whole process (see [repositoryFor]). */
private val repositories = java.util.concurrent.ConcurrentHashMap<Brand, VehicleRepository>()

/**
 * One repository per brand per process, so UI, workers, AutoLock and widgets share its session, vehicle list and control
 * tokens instead of re-fetching them from rate-limited APIs on every background wake.
 */
fun repositoryFor(brand: Brand, store: SessionStore, credentials: CredentialStore): VehicleRepository =
    repositories[brand] ?: repositories.computeIfAbsent(brand) { buildRepository(brand, store, credentials) }

/** Drops a signed-out brand's repository, so a later sign-in starts from a new one with nothing left from the old account. */
fun forgetRepository(brand: Brand) {
    repositories.remove(brand)
}

/** Builds the right repository for a brand's backend. */
private fun buildRepository(brand: Brand, store: SessionStore, credentials: CredentialStore): VehicleRepository {
    // Timed: construction can land on the main thread during a cold auto-login.
    val started = StartupTrace.begin()
    val repo = when {
        brand == Brand.KIA -> KiaRepository(KiaUsaApi(), store, credentials)
        brand.isCanada -> CanadaRepository(CanadaApi(brand), store, brand, credentials)
        brand.isEurope -> EuRepository(EuApi(brand), store, brand, credentials)
        else -> BlueLinkRepository(BlueLinkApi(brand), store, brand)
    }
    StartupTrace.end("repositoryFor(${brand.name}) [Api+OkHttp+repo]", started)
    return repo
}

/** The API's "this session or token is no longer valid" answers: 401, and 403 where a brand reports expiry that way. */
internal fun BlueLinkException.isUnauthorized(): Boolean = code == 401 || code == 403

/** Runs [block]; on a failure [isAuthFailure] accepts, renews via [reauthenticate] and runs it once more. */
internal suspend fun <S, T> withReauthOnce(
    session: S,
    isAuthFailure: (BlueLinkException) -> Boolean,
    reauthenticate: suspend (BlueLinkException) -> S,
    block: suspend (S) -> T,
): T = try {
    block(session)
} catch (e: BlueLinkException) {
    if (!isAuthFailure(e)) throw e
    block(reauthenticate(e))
}

/**
 * Runs [block] with a cached PIN control token for [vin], minting if absent and re-minting once on a 401
 * (an expired control token; session expiry is handled by withSession). Shared by Canada and EU.
 */
internal suspend fun <T> controlTokenAuth(
    cache: java.util.concurrent.ConcurrentHashMap<String, String>,
    vin: String,
    mint: suspend () -> String,
    block: suspend (String) -> T,
): T {
    val cached = cache[vin]
    try {
        val token = cached ?: mint().also { cache[vin] = it }
        return block(token)
    } catch (e: BlueLinkException) {
        if (e.code != 401 || cached == null) throw e
        val fresh = mint()
        cache[vin] = fresh
        return block(fresh)
    }
}

/** Hyundai/Genesis US repository: keeps the session in memory and renews it by refresh token (see [SessionRepository]). */
class BlueLinkRepository(
    private val api: BlueLinkApi,
    store: SessionStore,
    brand: Brand,
) : SessionRepository<SessionStore.Session>(store, brand) {
    /** In-memory session: store.load() can take seconds, and a cold start calls it several times in a row. */
    @Volatile
    private var cachedSession: SessionStore.Session? = null

    /** Signs in and persists the session; [pin] isn't validated by login, only stored for later command headers. */
    suspend fun login(username: String, password: String, pin: String) {
        val token = api.login(username, password)
        val session = SessionStore.Session.of(
            accessToken = token.accessToken, refreshToken = token.refreshToken, deviceId = null, username = username,
            pin = pin, brand = brand,
        )
        store.save(session)
        cachedSession = session
    }

    override fun clearCaches() {
        cachedSession = null
    }

    override suspend fun loadSession(): SessionStore.Session {
        cachedSession?.let { return it }
        val loadStartedAt = System.currentTimeMillis()
        val loaded = store.load(brand) ?: throw BlueLinkException("Not logged in")
        val loadMs = System.currentTimeMillis() - loadStartedAt
        if (loadMs > 500) {
            AppLog.log("BlueLinkRepository: store.load(${brand.label}) took ${loadMs}ms")
        }
        return loaded.also { cachedSession = it }
    }

    override fun SessionStore.Session.toSession(): SessionStore.Session = this

    override suspend fun adoptRenewedSession(fresh: SessionStore.Session): SessionStore.Session = fresh.also { cachedSession = it }

    /** Only with a refresh token to trade in: without one there is nothing to refresh, so the failure stands. */
    override fun isSessionFailure(e: BlueLinkException, session: SessionStore.Session): Boolean =
        e.isUnauthorized() && session.refreshToken != null

    override suspend fun renewSession(stored: SessionStore.Session, e: BlueLinkException): SessionStore.Session {
        val refreshed = api.refresh(stored.refreshToken ?: throw e)
        store.updateAccessToken(brand, refreshed.accessToken, refreshed.refreshToken)
        val updated = store.load(brand) ?: throw e
        cachedSession = updated
        return updated
    }

    // Stamp the brand code: the response doesn't carry it, and routing needs it.
    override suspend fun vehicles(): List<Vehicle> = withSession { s ->
        api.vehicles(s.accessToken, s.username).map { it.copy(brandIndicator = brand.code) }
    }

    override suspend fun status(v: Vehicle, refresh: Boolean): VehicleStatus? = withSession { s ->
        api.status(s.accessToken, s.username, s.pin, v, refresh)
    }

    override suspend fun location(v: Vehicle): GeoLocation? = withSession { s ->
        api.location(s.accessToken, s.username, s.pin, v)
    }

    override suspend fun trips(v: Vehicle): List<EvTrip> = withSession { s ->
        api.tripDetails(s.accessToken, s.username, s.pin, v)
    }

    override suspend fun lock(v: Vehicle) {
        withSession { s -> api.lock(s.accessToken, s.username, s.pin, v)?.let { follow(s, v, it, "lock") } }
    }

    override suspend fun unlock(v: Vehicle) {
        withSession { s -> api.unlock(s.accessToken, s.username, s.pin, v)?.let { follow(s, v, it, "unlock") } }
    }

    /**
     * Follows a door command ([tid]) until the server says it ran or failed, every few seconds for up to a minute. A failure is thrown
     * (marked [BlueLinkException.carRefused]); no verdict in time returns quietly, and the app then checks the car's own status. A key
     * user without the remote package had the server take the command and the car never do it, and the app said it was done.
     */
    private suspend fun follow(s: SessionStore.Session, v: Vehicle, tid: String, verb: String) {
        val startedAt = System.currentTimeMillis()
        LockLog.log("$verb taken by the server; asking for its verdict every ${FOLLOW_EVERY_MS}ms, up to $FOLLOW_ATTEMPTS times")
        repeat(FOLLOW_ATTEMPTS) { attempt ->
            delay(FOLLOW_EVERY_MS)
            val answer = suspendRunCatching { api.commandStatus(s.accessToken, s.username, s.pin, v, tid) }
            LockLog.log(
                "$verb verdict ${attempt + 1}/$FOLLOW_ATTEMPTS at ${System.currentTimeMillis() - startedAt}ms: " +
                    (answer.exceptionOrNull()?.let { LockLog.failure(it) } ?: "${answer.getOrNull()}"),
            )
            when (answer.getOrNull()) {
                "SUCCESS" -> { AppLog.log("Door command ($verb): the server says the car did it"); return }
                "ERROR" -> {
                    AppLog.log("Door command ($verb): the server says the car did NOT do it")
                    throw BlueLinkException(
                        "The car didn't $verb. The server says the command failed; remote lock may not be available on this account.",
                        carRefused = true,
                    )
                }
                else -> Unit
            }
        }
        AppLog.log("Door command ($verb): no verdict from the server yet; checking the car's status instead")
    }

    override suspend fun startClimate(v: Vehicle, req: ClimateRequest) {
        withSession { s -> api.startClimate(s.accessToken, s.username, s.pin, v, req) }
    }

    override suspend fun stopClimate(v: Vehicle) {
        withSession { s -> api.stopClimate(s.accessToken, s.username, s.pin, v) }
    }

    override suspend fun setChargeTargets(v: Vehicle, acPercent: Int, dcPercent: Int) {
        withSession { s -> api.setChargeTargets(s.accessToken, s.username, s.pin, v, acPercent, dcPercent) }
    }

    override suspend fun lastSurroundView(v: Vehicle): List<SurroundCapture> = withSession { s ->
        listOfNotNull(api.svmLatest(s.accessToken, s.username, s.pin, v))
    }

    override suspend fun requestSurroundView(v: Vehicle) {
        withSession { s ->
            val before = api.svmLatest(s.accessToken, s.username, s.pin, v)?.utcTime
            api.svmRequest(s.accessToken, s.username, s.pin, v)
            delay(SVM_FIRST_CHECK_MS)
            var waited = SVM_FIRST_CHECK_MS
            while (waited < SVM_TIMEOUT_MS) {
                val now = api.svmLatest(s.accessToken, s.username, s.pin, v)?.utcTime
                if (now != null && now != before) return@withSession Unit
                delay(SVM_POLL_MS)
                waited += SVM_POLL_MS
            }
            throw BlueLinkException("The car didn't send new photos within 2 minutes. Try Refresh later.")
        }
    }

    override suspend fun startCharge(v: Vehicle) {
        withSession { s -> api.startCharge(s.accessToken, s.username, s.pin, v) }
    }

    override val supportsHornLights: Boolean get() = true

    override suspend fun flashLights(v: Vehicle) {
        withSession { s -> api.flashLights(s.accessToken, s.username, s.pin, v) }
    }

    override suspend fun hornAndLights(v: Vehicle) {
        withSession { s -> api.hornAndLights(s.accessToken, s.username, s.pin, v) }
    }

    override suspend fun stopCharge(v: Vehicle) {
        withSession { s -> api.stopCharge(s.accessToken, s.username, s.pin, v) }
    }

}

/** What a Canada or EU account lists for each of its cars: enough to identify one and to build a [Vehicle] from. */
interface AccountVehicle {
    val id: String
    val name: String
    val model: String
    val vin: String
    val isEv: Boolean
    val colour: String? get() = null
    val trim: String? get() = null
}

/** The app's [Vehicle] for this account car, under [brand]. Canada and EU cars are all modern head units, so no generation applies. */
internal fun AccountVehicle.toVehicle(brand: Brand) = Vehicle(
    vin = vin,
    regId = id,
    name = name,
    model = model,
    generation = "",
    brandIndicator = brand.code,
    isEv = isEv,
    colour = colour,
    trim = trim,
)

/** The account's cars by VIN; [require] fetches only for an unseen car, throwing if the account lacks it. */
internal class SummaryCache<S : AccountVehicle> {
    private val byVin = java.util.concurrent.ConcurrentHashMap<String, S>()

    fun clear() = byVin.clear()

    suspend fun refresh(fetch: suspend () -> List<S>): List<S> =
        fetch().also { list ->
            byVin.clear()
            list.forEach { byVin[it.vin] = it }
        }

    suspend fun require(vin: String, fetch: suspend () -> List<S>): S =
        byVin[vin]
            ?: refresh(fetch).firstOrNull { it.vin == vin }
            ?: throw BlueLinkException("Car not found on this account")
}

/** How long the car takes to send a surround-view capture: the first look is after 15 s, then every 15 s, for up to 2 minutes. */
private const val SVM_FIRST_CHECK_MS = 15_000L
private const val SVM_POLL_MS = 15_000L
private const val SVM_TIMEOUT_MS = 120_000L

/** How often, and how many times, a door command's verdict is asked for: every 3 s for up to a minute. */
private const val FOLLOW_EVERY_MS = 3_000L
private const val FOLLOW_ATTEMPTS = 20

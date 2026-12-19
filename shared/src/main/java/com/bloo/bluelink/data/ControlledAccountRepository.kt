package com.bloo.bluelink.data

import java.util.concurrent.ConcurrentHashMap

/** A session that carries the PIN its control tokens are minted with. */
interface PinnedSession {
    val pin: String?
}

/** Europe's OneApp/CCI token set: a refresh needs the whole set, not just the CCS token. All null for other brands. */
data class CciTokens(
    val cciAccessToken: String? = null,
    val exchangeableToken: String? = null,
    val exchangeableRefreshToken: String? = null,
    val nonCcsToken: String? = null,
    val nonCcsRefreshToken: String? = null,
    val idToken: String? = null,
) {
    /** Which tokens are present, never their values. */
    override fun toString(): String {
        val present = listOfNotNull(
            "cciAccessToken".takeIf { cciAccessToken != null },
            "exchangeableToken".takeIf { exchangeableToken != null },
            "exchangeableRefreshToken".takeIf { exchangeableRefreshToken != null },
            "nonCcsToken".takeIf { nonCcsToken != null },
            "nonCcsRefreshToken".takeIf { nonCcsRefreshToken != null },
            "idToken".takeIf { idToken != null },
        )
        return "CciTokens(present=$present)"
    }
}

/** A controlled account's session: tokens, bound device and control PIN. Canada's and Kia's session types alias it. */
data class ControlSession(
    val token: String,
    val refresh: String?,
    val deviceId: String,
    override val pin: String?,
    // Europe only (see [CciTokens]).
    val cci: CciTokens = CciTokens(),
) : PinnedSession {
    /** Never the tokens or PIN: a logged object or an exception message must not carry them. */
    override fun toString(): String =
        "ControlSession(token=<redacted>, refresh=${if (refresh != null) "<redacted>" else "null"}, deviceId=<set>, " +
            "pin=${if (pin != null) "<redacted>" else "null"}, cci=$cci)"
}

typealias CanadaSession = ControlSession
typealias KiaSession = ControlSession
typealias EuSession = ControlSession

/**
 * A car on a controlled account, plus the one brand-specific field each needs: [year] (Canada's temperature table),
 * [ccs2] (Europe's protocol version), [key] (Kia US vinkey). [vin] defaults to [id].
 */
data class ControlVehicle(
    override val id: String,
    override val name: String,
    override val model: String,
    override val vin: String = id,
    override val isEv: Boolean,
    override val colour: String? = null,
    override val trim: String? = null,
    val year: Int? = null,
    val ccs2: Int = 0,
    val key: String = "",
    /** The odometer as the account lists it (Kia US: the car summary's mileage), or null where the account sends none. */
    val odometer: String? = null,
    /** Head-unit descriptors as the account lists them (Kia US: generation/genType/headUnitType/headUnitName). */
    val generation: String? = null,
    val genType: String? = null,
    val headUnitType: String? = null,
    val headUnitName: String? = null,
) : AccountVehicle

typealias CanadaVehicleSummary = ControlVehicle
typealias EuVehicleSummary = ControlVehicle
typealias KiaVehicleSummary = ControlVehicle

/**
 * Shared plumbing for the Canada, EU and Kia repositories on top of [SessionRepository]: the vehicle list cached by VIN
 * and PIN control tokens cached per VIN ([controlTokenAuth]).
 */
abstract class ControlledAccountRepository<S : PinnedSession, Sum : AccountVehicle>(
    store: SessionStore,
    brand: Brand,
) : SessionRepository<S>(store, brand) {
    private val summaries = SummaryCache<Sum>()
    private val controlTokens = ConcurrentHashMap<String, String>()

    /** Every vehicle on the account, from the brand's API. */
    protected abstract suspend fun fetchVehicles(s: S): List<Sum>

    /** A control token for [summary]'s car from the session's PIN; overridden only by brands whose commands need one. */
    protected open suspend fun mintControlToken(s: S, summary: Sum, pin: String): String =
        throw BlueLinkException("This brand's commands do not use a control token")

    /** The cross-brand [Vehicle] for a summary. A brand whose cars identify themselves differently overrides it. */
    protected open fun Sum.asVehicle(): Vehicle = toVehicle(brand)

    /** Drops every cached control token, for when the session they were minted for is gone. */
    protected fun clearControlTokens() = controlTokens.clear()

    override fun clearCaches() {
        summaries.clear()
        controlTokens.clear()
    }

    /** The cached control tokens and car keys (Kia's vinkeys) were minted for the dead session, so they go with it. */
    override suspend fun adoptRenewedSession(fresh: SessionStore.Session): S {
        clearCaches()
        return fresh.toSession()
    }

    override suspend fun vehicles(): List<Vehicle> = withSession { s -> fetchSummaries(s).map { it.asVehicle() } }

    /** Runs [block] with a control token for [v]'s car: minted once and cached, and minted again if the command itself 401s. */
    protected suspend fun <T> withCommandAuth(v: Vehicle, block: suspend (S, Sum, String) -> T): T = withSession { s ->
        val summary = summaryFor(s, v)
        controlTokenAuth(controlTokens, v.vin, mint = { mintControlToken(s, summary, s.pin.orEmpty()) }) { token ->
            block(s, summary, token)
        }
    }

    protected suspend fun fetchSummaries(s: S): List<Sum> = summaries.refresh { fetchVehicles(s) }

    protected suspend fun summaryFor(s: S, v: Vehicle): Sum = summaries.require(v.vin) { fetchVehicles(s) }
}

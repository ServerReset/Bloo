package com.bloo.bluelink.data

import java.math.BigInteger
import java.security.KeyFactory
import java.security.spec.RSAPublicKeySpec
import java.util.Base64
import java.util.UUID
import javax.crypto.Cipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody



/** Client for Hyundai, Kia and Genesis Europe on CCAPI ("CCS2"); per-brand differences live in [EuBrandConfig]. */
class EuApi(internal val brand: Brand) {
    init {
        require(brand.isEurope) { "EuApi requires a Europe brand, got $brand" }
    }

    internal val host get() = brand.host

    internal val userApi get() = "${brand.baseUrl}/api/v1/user/"
    internal val spa get() = "${brand.baseUrl}/api/v1/spa/"
    internal val spaV2 get() = "${brand.baseUrl}/api/v2/spa/"
    internal val serviceId get() = brand.clientId

    internal val clientSecret get() = brand.clientSecret

    /** Everything that differs between the three Europe brands; see [EuBrandConfig]. */
    internal val config = EuBrandConfig.of(brand)

    // Sign-in form / identity host (idpconnect-eu.<brand>.com).
    internal val loginFormHost get() = config.loginFormHost

    // --- OneApp/CCI login ---------------------------------------------------
    // The WAF 403s the legacy IDPConnect client_id; the OneApp one's code is exchanged at cci-api-eu.<brand>.com,
    // then token-exchanged for a CCS token ccapi accepts. Ported from KiaUvoApiEU._login_with_password_cci.
    internal val oneAppClientId get() = config.oneAppClientId
    internal val oneAppRedirectUri get() = config.oneAppRedirectUri
    internal val cciApiUrl get() = config.cciApiUrl
    internal val cciPackageId get() = config.cciPackageId
    internal val cciClientName get() = config.cciClientName
    internal val cciClientVersion get() = config.cciClientVersion
    internal val cciClientOsVersion get() = config.cciClientOsVersion
    internal val cciNotificationProvider get() = config.cciNotificationProvider

    companion object {
        private const val USER_AGENT_OKHTTP = "okhttp/3.12.0"
        // The IDPConnect authorize endpoint 400s without the "_CCS_APP_AOS" suffix.
        internal const val USER_AGENT_IDP =
            "Mozilla/5.0 (Linux; Android 4.1.1; Galaxy Nexus Build/JRO03C) AppleWebKit/535.19 " +
                "(KHTML, like Gecko) Chrome/18.0.1025.166 Mobile Safari/535.19_CCS_APP_AOS"

        /** A fresh device id (persisted; the ccsp-device-id is derived per login). */
        fun newDeviceId(): String = UUID.randomUUID().toString()

        // Force refresh polls /latest (≈20s cap) until the timestamp advances; small for EU's strict rate limits.
        private const val REFRESH_POLLS = 5
        private const val REFRESH_POLL_INTERVAL_MS = 4000L

        private val sharedJson = ApiHttp.json

        internal val sharedClient: OkHttpClient get() = ApiHttp.client
    }

    internal val json get() = sharedJson

    internal val jsonMedia = "application/json;charset=UTF-8".toMediaType()

    internal val client: OkHttpClient get() = sharedClient

    // The CCAPI stamp binds to the request time in Unix SECONDS (see EuStamp).
    internal fun nowStamp(): String = EuStamp.generate(config.appId, config.cfb, System.currentTimeMillis() / 1000)

    // --- Headers -------------------------------------------------------------

    /** CCAPI service headers every prd.eu-ccapi call needs (pre- or post-auth). */
    internal fun Request.Builder.apiHeaders(): Request.Builder = this
        .header("Content-Type", "application/json;charset=UTF-8")
        .header("ccsp-service-id", serviceId)
        .header("ccsp-application-id", config.appId)
        .header("Stamp", nowStamp())
        .header("Host", host)
        .header("Connection", "Keep-Alive")
        .header("Accept-Encoding", "gzip")
        .header("User-Agent", USER_AGENT_OKHTTP)

    /** [apiHeaders] plus the bearer access token, device id and CCS2-support flag. */
    internal fun Request.Builder.authHeaders(session: EuSession, ccs2: Int): Request.Builder =
        apiHeaders()
            // Stored sessions may already carry "Bearer "; doubled, it 403s.
            .header("Authorization", "Bearer " + session.token.removePrefix("Bearer ").trim())
            .header("ccsp-device-id", session.deviceId)
            .header("Ccuccs2protocolsupport", ccs2.toString())

    /** [authHeaders] with the PIN-derived control token (already "Bearer ...") in Authorization and AuthorizationCCSP. */
    internal fun Request.Builder.commandHeaders(session: EuSession, ccs2: Int, controlToken: String): Request.Builder =
        authHeaders(session, ccs2)
            .header("Authorization", controlToken)
            .header("AuthorizationCCSP", controlToken)

    // --- Auth ----------------------------------------------------------------

    /** Registers for CCAPI push only to mint the `ccsp-device-id`; ported from KiaUvoApiEU._get_device_id. */
    suspend fun register(): String = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("pushRegId", UUID.randomUUID().toString().replace("-", "").take(64))
            put("pushType", config.pushType)
            put("uuid", UUID.randomUUID().toString())
        }.toString().toRequestBody(jsonMedia)
        val req = Request.Builder().url(spa + "notifications/register").post(body).apiHeaders().build()
        call(req).path("resMsg", "deviceId").str()
            ?: throw BlueLinkException("Europe device registration failed")
    }

    /** Exchange the refresh token for a fresh access token (no re-login). */
    suspend fun refresh(session: EuSession): EuSession = withContext(Dispatchers.IO) {
        // A OneApp/CCI session refreshes through its CCI tokens; the CCS token can't refresh alone.
        if (session.cci.cciAccessToken != null || session.cci.nonCcsToken != null) return@withContext refreshCci(session)
        val refresh = session.refresh
            ?: throw BlueLinkException("Session expired - please sign in again", code = 401)
        val form = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", refresh)
            .add("client_id", serviceId)
            .add("client_secret", clientSecret)
            .build()
        val req = Request.Builder().url("$loginFormHost/auth/api/v2/user/oauth2/token")
            .header("User-Agent", USER_AGENT_IDP).post(form).build()
        val root = call(req)
        val access = root.path("access_token").str()
            ?: throw BlueLinkException("Session expired - please sign in again", code = 401)
        session.copy(token = access, refresh = root.path("refresh_token").str() ?: refresh)
    }

    /** Mint the short-lived control token by verifying the PIN (PUT user/pin); [EuRepository] caches it. */
    suspend fun controlToken(session: EuSession, pin: String): String = withContext(Dispatchers.IO) {
        // A malformed PIN gets a bare 400, which reads as an outage.
        val cleanPin = pin.trim()
        if (cleanPin.length != 4 || !cleanPin.all { it.isDigit() }) {
            throw BlueLinkException("Enter your 4-digit ${Brand.shortLabel(brand)} service PIN to send commands")
        }
        val body = buildJsonObject { put("deviceId", session.deviceId); put("pin", cleanPin) }
            .toString().toRequestBody(jsonMedia)
        // "pin?token=", with the empty query, exactly as the reference (ApiImplType1._get_control_token) sends it.
        val req = Request.Builder().url(userApi + "pin?token=")
            .header("Content-Type", "application/json")
            // As in authHeaders: never send "Bearer Bearer".
            .header("Authorization", "Bearer " + session.token.removePrefix("Bearer ").trim())
            .header("Host", host)
            .header("Accept-Encoding", "gzip")
            .header("User-Agent", USER_AGENT_OKHTTP)
            .put(body).build()
        val token = try {
            call(req).path("controlToken").str()
        } catch (e: BlueLinkException) {
            if (e.code == 400) throw BlueLinkException("Incorrect service PIN", code = 400) else throw e
        } ?: throw BlueLinkException("Incorrect service PIN")
        if (token.startsWith("Bearer ")) token else "Bearer $token"
    }

    // --- Status / location ---------------------------------------------------

    /** Latest CCS2 state (carstatus is on v1; only control commands are on v2). */
    suspend fun status(session: EuSession, v: EuVehicleSummary, refresh: Boolean): VehicleStatus? =
        withContext(Dispatchers.IO) {
            val base = spa + "vehicles/${v.id}/ccs2/carstatus"
            fun readLatest(): JsonObject? =
                call(Request.Builder().url("$base/latest").get().authHeaders(session, v.ccs2).build())
                    .path("resMsg", "state", "Vehicle") as? JsonObject

            if (!refresh) return@withContext readLatest()?.let { parseStatus(it).copy(reported = ReportedFacts.flatten(it)) }

            val before = readLatest()
            val beforeDate = before.path("Date").str()
            // Wake the car (best-effort - the wake returns an async envelope, not state).
            runCatching { call(Request.Builder().url(base).get().authHeaders(session, v.ccs2).build()) }
            repeat(REFRESH_POLLS) {
                delay(REFRESH_POLL_INTERVAL_MS)
                val now = readLatest()
                if (now != null && now.path("Date").str() != beforeDate) return@withContext parseStatus(now).copy(reported = ReportedFacts.flatten(now))
            }
            (before ?: readLatest())?.let { parseStatus(it).copy(reported = ReportedFacts.flatten(it)) }
        }

    /** Parked GPS via `/location/park` (carstatus doesn't reliably carry one); not rate-limited. */
    suspend fun location(session: EuSession, v: EuVehicleSummary): GeoLocation? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(spa + "vehicles/${v.id}/location/park")
            .get().authHeaders(session, v.ccs2).build()
        val loc = call(req).path("resMsg") ?: return@withContext null
        val lat = loc.path("coord", "lat").dbl()
        val lon = loc.path("coord", "lon").dbl()
        if (lat != null && lon != null) GeoLocation(lat, lon, loc.path("speed", "value").dbl()) else null
    }

    // --- Commands ------------------------------------------------------------
    // CCS2 lock/charge/climate: POST to the ccs2 control endpoints with the control token.
    // Charge target is a v1 endpoint. Bodies ported from ApiImplType1.

    suspend fun lock(session: EuSession, v: EuVehicleSummary, controlToken: String) =
        control(session, v, controlToken, "door", buildJsonObject { put("command", "close") })

    suspend fun unlock(session: EuSession, v: EuVehicleSummary, controlToken: String) =
        control(session, v, controlToken, "door", buildJsonObject { put("command", "open") })

    suspend fun startCharge(session: EuSession, v: EuVehicleSummary, controlToken: String) =
        control(session, v, controlToken, "charge", buildJsonObject { put("command", "start") })

    suspend fun stopCharge(session: EuSession, v: EuVehicleSummary, controlToken: String) =
        control(session, v, controlToken, "charge", buildJsonObject { put("command", "stop") })

    internal suspend fun control(
        session: EuSession, v: EuVehicleSummary, controlToken: String, path: String, cmd: JsonObject,
    ) = withContext(Dispatchers.IO) {
        val req = if (v.ccs2 == 0) {
            // A car without the CCS2 protocol takes the older v1 control (as the reference client sends it): the same verb as
            // "action" with this device's id, and the ordinary signed-in headers. It was sent the CCS2 call it does not understand.
            val action = (cmd["command"] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
            val body = buildJsonObject { put("action", action); put("deviceId", session.deviceId) }
            Request.Builder().url(spa + "vehicles/${v.id}/control/$path")
                .post(body.toString().toRequestBody(jsonMedia))
                .authHeaders(session, v.ccs2).build()
        } else {
            Request.Builder().url(spaV2 + "vehicles/${v.id}/ccs2/control/$path")
                .post(cmd.toString().toRequestBody(jsonMedia))
                .commandHeaders(session, v.ccs2, controlToken).build()
        }
        call(req)
        Unit
    }

    // --- Plumbing ------------------------------------------------------------

    /** RSA-PKCS1v1.5-encrypt [password] with the base64url JWK modulus/exponent, as lowercase hex (as the reference does). */
    internal fun rsaEncryptHex(password: String, nB64Url: String, eB64Url: String): String {
        fun decodeUrl(s: String): ByteArray {
            val padded = s + "=".repeat((4 - s.length % 4) % 4)
            return Base64.getUrlDecoder().decode(padded)
        }
        val key = KeyFactory.getInstance("RSA").generatePublic(
            RSAPublicKeySpec(BigInteger(1, decodeUrl(nB64Url)), BigInteger(1, decodeUrl(eB64Url))),
        )
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return cipher.doFinal(password.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    /** Runs [request] and returns parsed JSON; throws on non-2xx or in-band `retCode == "F"` (expiry maps to 401). */
    internal fun call(request: Request, httpClient: OkHttpClient = this.client): JsonElement =
        ResponseFraming.retryOnceOnFreshConnection(request) { rawCall(it, httpClient) }

    internal fun rawCall(request: Request, httpClient: OkHttpClient): JsonElement =
        httpClient.newCall(request).execute().use { resp ->
            val text = resp.bodyWithSlowReadLog()
            val root = if (text.isBlank()) JsonObject(emptyMap())
            else runCatching { json.parseToJsonElement(text) }.getOrNull() ?: JsonObject(emptyMap())
            val where = "${request.method} ${request.url.encodedPath}"
            // In-band resCode/resMsg can come with a 2xx or 4xx; codes from the reference's _check_response_for_errors.
            val resCode = root.path("resCode").str()
            val resMsg = root.path("resMsg").str()

            // 4004 "Duplicate request": the command already landed, so accept it and never retry.
            if (resCode == "4004") {
                AppLog.log("$where: duplicate request - already accepted, ignoring")
                return@use root
            }

            // Only expiry retries (as 401): 7501 auth, 4002 bad deviceId, "token expired", or HTTP 401. A bare 403 is terminal.
            val expired = resp.code == 401 || resCode == "7501" || resCode == "4002" ||
                (resMsg?.contains("token", true) == true && resMsg.contains("expired", true))

            if (!resp.isSuccessful || root.path("retCode").str() == "F") {
                val msg = resMsg ?: friendly(resp.code, text)
                AppLog.log("ERROR ${resp.code} $where: $msg (resCode $resCode)")
                throw BlueLinkException("$msg [$where]", code = if (expired) 401 else resp.code)
            }
            root
        }

    internal fun friendly(code: Int, body: String): String =
        friendlyFailure(json, body, "Europe", code) { obj ->
            (obj["resMsg"] ?: obj.path("error", "message"))?.str()
        }

    /**
     * 12V reading filtered as the reference's `normalize_battery_soc`: SensorReliability 1 flags it unreliable
     * (e.g. after a 12V reset), and values outside 0..100 are sentinels.
     */
    internal fun normalizeBattery12V(level: Int?, sensorReliability: Int?): Int? {
        if (sensorReliability == 1) return null
        if (level == null || level !in 0..100) return null
        return level
    }
}

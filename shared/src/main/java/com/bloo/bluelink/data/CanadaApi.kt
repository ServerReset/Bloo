package com.bloo.bluelink.data

import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

// A Canada session's deviceId must stay stable: the 90-day remembered device (mfaYn) is bound to it; a new one forces an OTP.

/** Step 1 of Canada sign-in: a session (device remembered), or an MFA challenge for [CanadaApi.sendOtp] + [CanadaApi.verifyOtpAndComplete]. */
sealed interface CanadaAuth {
    data class LoggedIn(val session: CanadaSession) : CanadaAuth
    data class OtpRequired(val userInfoUuid: String, val email: String?) : CanadaAuth
}

/** Client for the Hyundai/Genesis/Kia Canada backend: one API shape and client across the three, differing only by host. */
class CanadaApi(override val brand: Brand) : BrandEndpoints {
    init {
        require(brand.isCanada) { "CanadaApi requires a Canada brand, got $brand" }
    }

    internal val apiUrl get() = "${brand.baseUrl}/"
    companion object {
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/130.0.0.0 Mobile Safari/537.36"
        private const val MFA_API_CODE = "0107"


        // Celsius half-degree tables the hex setpoint indexes into (pre-2020 cars use the narrower one).
        // Ported from KiaUvoApiCA temperature_range_c_old/_new.
        internal val TEMP_RANGE_OLD: List<Double> = (32..63).map { it * 0.5 }
        internal val TEMP_RANGE_NEW: List<Double> = (28..63).map { it * 0.5 }
        internal const val TEMP_RANGE_MODEL_YEAR = 2020
    }

    internal val json get() = ApiHttp.json

    internal val jsonMedia = "application/json;charset=UTF-8".toMediaType()

    internal val client: OkHttpClient get() = ApiHttp.client

    // --- Headers -----------------------------------------------------------

    /** Headers every call needs, authenticated or not. */
    internal fun Request.Builder.apiHeaders(deviceId: String): Request.Builder =
        if (brand == Brand.GENESIS_CA) genesisAppHeaders(deviceId) else portalHeaders(deviceId)

    /**
     * Genesis Canada signs in as its phone app does (the reference client's Genesis profile): the app's user agent, "from: SPA",
     * brand G and Genesis's own client keys, not the web portal's shape the other two brands use.
     */
    private fun Request.Builder.genesisAppHeaders(deviceId: String): Request.Builder = this
        .header("Content-Type", "application/json;charset=UTF-8")
        .header("User-Agent", "okhttp/4.12.0")
        .header("from", "SPA")
        .header("brand", "G")
        .header("offset", gmtOffsetHours())
        .header("language", "0")
        .header("client_id", clientId)
        .header("client_secret", clientSecret)
        .header("Deviceid", Base64.getEncoder().encodeToString(deviceId.toByteArray(Charsets.UTF_8)))

    /** The web portal's headers, which Hyundai and Kia Canada sign in with. */
    private fun Request.Builder.portalHeaders(deviceId: String): Request.Builder = this
        .header("Content-Type", "application/json;charset=UTF-8")
        .header("Accept", "application/json, text/plain, */*")
        .header("Accept-Language", "en-CA,en-US;q=0.8,en;q=0.5,fr;q=0.3")
        .header("User-Agent", USER_AGENT)
        .header("from", "CWP")
        .header("offset", gmtOffsetHours())
        .header("language", "0")
        .header("Origin", "https://$host")
        .header("Referer", "https://$host/login")
        .header("client_id", clientId)
        .header("client_secret", clientSecret)
        .header("Deviceid", Base64.getEncoder().encodeToString(deviceId.toByteArray(Charsets.UTF_8)))

    /** [apiHeaders] plus the access token every authenticated call needs. */
    internal fun Request.Builder.authHeaders(session: CanadaSession): Request.Builder =
        apiHeaders(session.deviceId).header("accessToken", session.token)

    /** [authHeaders] plus which car a vehicle-scoped call applies to. */
    internal fun Request.Builder.vehicleHeaders(session: CanadaSession, vehicleId: String): Request.Builder =
        authHeaders(session).header("vehicleId", vehicleId)

    /** [vehicleHeaders] plus the PIN-derived auth token a command needs. */
    internal fun Request.Builder.commandHeaders(session: CanadaSession, vehicleId: String, pAuth: String): Request.Builder =
        vehicleHeaders(session, vehicleId).header("pAuth", pAuth).header("from", "SPA")

    // --- Auth ----------------------------------------------------------------

    /** Step 1: username/password; a session if within the 90-day mfaYn grant, else an MFA challenge. */
    suspend fun authUser(username: String, password: String, deviceId: String, pin: String?): CanadaAuth =
        withContext(Dispatchers.IO) {
            val body = buildJsonObject { put("loginId", username); put("password", password) }
                .toString().toRequestBody(jsonMedia)
            val req = Request.Builder().url(apiUrl + "v2/login").post(body).apiHeaders(deviceId).build()
            val root = call(req)
            val token = root.path("result", "token")
            val accessToken = token.path("accessToken").str()
            if (accessToken != null) {
                return@withContext CanadaAuth.LoggedIn(
                    CanadaSession(accessToken, token.path("refreshToken").str(), deviceId, pin),
                )
            }
            // Device isn't remembered -- resolve where the OTP can be delivered.
            val selBody = buildJsonObject { put("mfaApiCode", MFA_API_CODE); put("userAccount", username) }
                .toString().toRequestBody(jsonMedia)
            val selReq = Request.Builder().url(apiUrl + "mfa/selverifmeth").post(selBody).apiHeaders(deviceId).build()
            val selRoot = call(selReq)
            val uuid = selRoot.path("result", "userInfoUuid").str()
                ?: throw BlueLinkException("Canada sign-in failed: no verification method offered")
            val email = (selRoot.path("result", "emailList") as? JsonArray)?.firstOrNull()?.str()
                ?: selRoot.path("result", "userAccount").str()
                ?: username
            CanadaAuth.OtpRequired(uuid, email)
        }

    /** Step 2a: email the one-time code. Returns the otpKey [verifyOtpAndComplete] needs. */
    suspend fun sendOtp(userInfoUuid: String, email: String, deviceId: String): String = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("otpMethod", "E")
            put("mfaApiCode", MFA_API_CODE)
            put("userAccount", email)
            put("userPhone", "")
            put("userInfoUuid", userInfoUuid)
        }.toString().toRequestBody(jsonMedia)
        val req = Request.Builder().url(apiUrl + "mfa/sendotp").post(body).apiHeaders(deviceId).build()
        call(req).path("result", "otpKey").str()
            ?: throw BlueLinkException("Couldn't send the verification code - please try again.")
    }

    /** Step 2b: verify the code and mint a session (remembering this device for 90 days). */
    suspend fun verifyOtpAndComplete(
        username: String, email: String, otpKey: String, otpCode: String, deviceId: String, pin: String?,
    ): CanadaSession = withContext(Dispatchers.IO) {
        val validateBody = buildJsonObject {
            put("otpNo", otpCode); put("userAccount", username); put("otpKey", otpKey); put("mfaApiCode", MFA_API_CODE)
        }.toString().toRequestBody(jsonMedia)
        val validateReq = Request.Builder().url(apiUrl + "mfa/validateotp").post(validateBody).apiHeaders(deviceId).build()
        val validateRoot = call(validateReq)
        val validationKey = validateRoot.path("result", "otpValidationKey").str()
            ?: validateRoot.path("result", "validationKey").str()
            ?: validateRoot.path("result", "otpKey").str()
            ?: throw BlueLinkException("Invalid code - please try again.")

        val genBody = buildJsonObject {
            put("userAccount", username); put("otpEmail", email); put("mfaApiCode", MFA_API_CODE)
            put("otpValidationKey", validationKey); put("mfaYn", "Y")
        }.toString().toRequestBody(jsonMedia)
        val genReq = Request.Builder().url(apiUrl + "mfa/genmfatkn").post(genBody).apiHeaders(deviceId).build()
        val genRoot = call(genReq)
        val token = genRoot.path("result", "token")
        val accessToken = token.path("accessToken").str()
            ?: throw BlueLinkException("Sign-in failed after verifying the code - please try again.")
        CanadaSession(accessToken, token.path("refreshToken").str(), deviceId, pin)
    }

    // --- Vehicles / PIN auth --------------------------------------------------

    /** Every vehicle registered on this account. */
    suspend fun vehicles(session: CanadaSession): List<CanadaVehicleSummary> = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(apiUrl + "vhcllst")
            .post(ByteArray(0).toRequestBody(null)).authHeaders(session).build()
        val list = call(req).path("result", "vehicles") as? JsonArray ?: JsonArray(emptyList())
        list.mapNotNull { entry ->
            val (o, id) = accountCar(entry) ?: return@mapNotNull null
            CanadaVehicleSummary(
                id = id,
                name = vehicleDisplayName(o["nickName"]?.str(), o["modelName"]?.str(), id),
                model = listOfNotNull(o["modelYear"]?.str(), o["modelName"]?.str()).joinToString(" ").ifBlank { "Car" },
                vin = o["vin"]?.str() ?: id,
                year = o["modelYear"]?.str()?.toIntOrNull(),
                // fuelKindCode is undocumented; 4 is a guess from Kia US's pure-EV fuelType.
                isEv = o["fuelKindCode"].let { fk ->
                    fk?.int() == 4 || fk?.str()?.trim()?.uppercase() in setOf("E", "EV")
                },
                colour = paintOf(o).colour,
                trim = paintOf(o).trim,
            )
        }
    }

    /** The PIN-derived token (pAuth) every command needs, by verifying the PIN for this vehicle. */
    suspend fun pinAuth(session: CanadaSession, vehicleId: String, pin: String): String = withContext(Dispatchers.IO) {
        val body = buildJsonObject { put("pin", pin) }.toString().toRequestBody(jsonMedia)
        val req = Request.Builder().url(apiUrl + "vrfypin").post(body).vehicleHeaders(session, vehicleId).build()
        call(req).path("result", "pAuth").str()
            ?: throw BlueLinkException("Incorrect service PIN")
    }

    // --- Bluelink Store (features on demand) -----------------------------------

    /** fod/gtfodacctkn: a Bluelink Store token (no PIN). Asked even when the car doesn't list "Fod"; the store page decides. */
    suspend fun storeAccess(s: CanadaSession, vehicleId: String): StoreAccess = withContext(Dispatchers.IO) {
        val body = buildJsonObject { }.toString().toRequestBody(jsonMedia)
        val req = Request.Builder().url(apiUrl + "fod/gtfodacctkn").post(body).vehicleHeaders(s, vehicleId).build()
        val result = call(req)
        val token = result.path("result", "accessToken").str()
            ?: throw BlueLinkException("Bluelink didn't hand out a store token for this car")
        StoreAccess(
            token = token,
            expiresIn = result.path("result", "expiresIn").str()?.takeIf { it.isNotBlank() },
            rerouteUrl = result.path("result", "rerouteUrl").str()?.takeIf { it.isNotBlank() },
        )
    }

    // --- Status / location -----------------------------------------------------

    /** Cached (or, if [refresh], freshly-woken) status. */
    suspend fun status(session: CanadaSession, v: CanadaVehicleSummary, refresh: Boolean): VehicleStatus? =
        withContext(Dispatchers.IO) {
            val path = if (refresh) "rltmvhclsts" else "lstvhclsts"
            val req = Request.Builder().url(apiUrl + path)
                .post(ByteArray(0).toRequestBody(null)).vehicleHeaders(session, v.id).build()
            val statusObj = call(req).path("result", "status") as? JsonObject ?: return@withContext null
            parseStatus(statusObj, v.year).copy(reported = ReportedFacts.flatten(statusObj))
        }

    /** Last-known GPS fix; PIN-gated like other Canada commands. */
    suspend fun location(session: CanadaSession, v: CanadaVehicleSummary, pAuth: String): GeoLocation? =
        withContext(Dispatchers.IO) {
            val body = buildJsonObject { put("pin", session.pin.orEmpty()) }.toString().toRequestBody(jsonMedia)
            val req = Request.Builder().url(apiUrl + "fndmcr").post(body)
                .commandHeaders(session, v.id, pAuth).build()
            val root = call(req)
            val lat = root.path("result", "coord", "lat").dbl()
            val lon = root.path("result", "coord", "lon").dbl()
            if (lat != null && lon != null) GeoLocation(lat, lon) else null
        }

    // --- Commands --------------------------------------------------------------

    /** Locks the doors; returns the transaction id to follow with [commandStatus], when the server gives one. */
    suspend fun lock(session: CanadaSession, v: CanadaVehicleSummary, pAuth: String): String? =
        trackedPinCommand("drlck", session, v, pAuth)

    /** Unlocks the doors; returns the transaction id to follow. */
    suspend fun unlock(session: CanadaSession, v: CanadaVehicleSummary, pAuth: String): String? =
        trackedPinCommand("drulck", session, v, pAuth)

    /**
     * What the server says became of a command ([tid] from its answer), as the reference client reads rmtsts: "C" done, "P" still
     * running, anything else (or an error envelope) failed; null when the answer could not be read.
     */
    suspend fun commandStatus(session: CanadaSession, v: CanadaVehicleSummary, pAuth: String, tid: String): String? =
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url(apiUrl + "rmtsts").post("{}".toRequestBody(jsonMedia))
                .commandHeaders(session, v.id, pAuth).header("transactionId", tid).build()
            client.newCall(req).execute().use { resp ->
                val root = runCatching { json.parseToJsonElement(resp.body.string()) }.getOrNull() ?: return@use null
                if (root.path("responseHeader", "responseCode").int() == 1) return@use "F"
                root.path("result", "transaction", "apiResult").str()
            }
        }

    /** [pinCommand], also returning the transaction id from the answer's headers, to follow with [commandStatus]. */
    internal suspend fun trackedPinCommand(path: String, session: CanadaSession, v: CanadaVehicleSummary, pAuth: String): String? =
        withContext(Dispatchers.IO) {
            val body = buildJsonObject { put("pin", session.pin.orEmpty()) }.toString().toRequestBody(jsonMedia)
            var tid: String? = null
            val req = Request.Builder().url(apiUrl + path).post(body).commandHeaders(session, v.id, pAuth).build()
            // The same checks as every call (in-band errors, expired sessions), with the transaction id read on the way.
            val tracked = client.newBuilder().addNetworkInterceptor { chain ->
                chain.proceed(chain.request()).also { tid = it.header("transactionId") }
            }.build()
            executeJson(tracked, json, req, ::friendly) { root, r, httpCode -> inBandCheck(root, r, httpCode) }
            AppLog.log("Command $path: taken by the server, ${if (tid != null) "following its transaction" else "no transaction id to follow"}")
            tid
        }

    suspend fun stopClimate(session: CanadaSession, v: CanadaVehicleSummary, pAuth: String) =
        pinCommand(if (v.isEv) "evc/rfoff" else "rmtstp", session, v, pAuth)

    suspend fun startCharge(session: CanadaSession, v: CanadaVehicleSummary, pAuth: String) =
        pinCommand("evc/rcstrt", session, v, pAuth)

    suspend fun stopCharge(session: CanadaSession, v: CanadaVehicleSummary, pAuth: String) =
        pinCommand("evc/rcstp", session, v, pAuth)

    /** Set EV charge target SOC for AC (plugType 1) and DC (plugType 0) percent. */
    suspend fun setChargeTargets(
        session: CanadaSession, v: CanadaVehicleSummary, pAuth: String, acPercent: Int, dcPercent: Int,
    ) = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("tsoc", buildJsonArray {
                add(buildJsonObject { put("plugType", 0); put("level", dcPercent) })
                add(buildJsonObject { put("plugType", 1); put("level", acPercent) })
            })
            put("pin", session.pin.orEmpty())
        }.toString().toRequestBody(jsonMedia)
        val req = Request.Builder().url(apiUrl + "evc/setsoc").post(body).commandHeaders(session, v.id, pAuth).build()
        call(req)
        Unit
    }

    /** A PIN-gated command whose body is just the PIN. */
    internal suspend fun pinCommand(path: String, session: CanadaSession, v: CanadaVehicleSummary, pAuth: String) =
        withContext(Dispatchers.IO) {
            val body = buildJsonObject { put("pin", session.pin.orEmpty()) }.toString().toRequestBody(jsonMedia)
            val req = Request.Builder().url(apiUrl + path).post(body).commandHeaders(session, v.id, pAuth).build()
            call(req)
            Unit
        }

    // --- Plumbing ----------------------------------------------------------

    /** Runs [request]: non-2xx and Canada's in-band error codes throw; an expired session surfaces as 401 so the repository re-authenticates. */
    internal fun call(request: Request): JsonElement = executeJson(client, json, request, ::friendly) { root, req, httpCode -> inBandCheck(root, req, httpCode) }

    /** A 2xx can still carry an in-band error (per KiaUvoApiCA): thrown, with dead-session codes as 401 so the repository signs in again. */
    private fun inBandCheck(root: JsonElement, req: Request, httpCode: Int) {
        val respCode = root.path("responseHeader", "responseCode").int()
        if (respCode != null && respCode != 0) {
            val errCode = root.path("error", "errorCode").str()
            // 7110 "OTP required" is not a failure: authUser falls through to the MFA flow.
            if (errCode == "7110") return
            val msg = root.path("error", "errorDesc").str()
                ?: root.path("error", "errorMessage").str()
                ?: "Canada request failed (${errCode ?: respCode})"
            // Dead-session codes surface as 401 so CanadaRepository.withSession re-authenticates.
            val expired = errCode in setOf("7402", "7403", "7404", "7549", "7602", "7606")
            AppLog.log("ERROR ${req.method} ${req.url.encodedPath}: $msg (code $errCode)")
            throw BlueLinkException(msg, code = if (expired) 401 else httpCode, serverCode = errCode)
        }
    }

    internal fun friendly(code: Int, body: String): String =
        friendlyFailure(json, body, "Canada", code) { obj ->
            (obj.path("error", "errorDesc") ?: obj["responseDesc"] ?: obj.path("status", "errorMessage"))?.str()
        }
}

/** What the Bluelink Store's web page needs: a short-lived token (its "t" cookie), how long it lasts, and the address Bluelink reroutes to, if any. */
data class StoreAccess(val token: String, val expiresIn: String?, val rerouteUrl: String?)

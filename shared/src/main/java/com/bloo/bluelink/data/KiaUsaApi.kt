package com.bloo.bluelink.data

import java.util.UUID
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import com.bloo.bluelink.suspendRunCatching

/**
 * Client for Kia US "Kia Connect" (api.owners.kia.com), ported from hyundai_kia_connect_api KiaUvoApiUSA:
 * OTP-gated login yielding a session id + reusable rmtoken; commands keyed by `sid` + `vinkey`.
 */
class KiaUsaApi {
    companion object {
        val BASE = Brand.KIA.host
        val API = "${Brand.KIA.baseUrl}/apigw/v1/"
        private val CLIENT_ID = Brand.KIA.clientId
        private val SECRET_KEY = Brand.KIA.clientSecret
        // An iOS Kia Connect UA: the API appears to key behavior off a recognized User-Agent.
        private const val USER_AGENT = "KIAPrimo_iOS/37 CFNetwork/1335.0.3.4 Darwin/21.6.0"


        /** Cached because construction is costly and runs on every request; ThreadLocal as it isn't thread-safe. */
        private val rfc1123Format = ThreadLocal.withInitial {
            SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US)
                .apply { timeZone = TimeZone.getTimeZone("GMT") }
        }
    }

    internal val json get() = ApiHttp.json

    internal val jsonMedia = "application/json;charset=utf-8".toMediaType()

        /** The authUser body; only the first sign-in call sends tncFlag (terms accepted). */
        internal fun authUserBody(deviceId: String, username: String, password: String, withTnc: Boolean): okhttp3.RequestBody =
            buildJsonObject {
                put("deviceKey", deviceId)
                put("deviceType", 2)
                put("userCredential", buildJsonObject { put("userId", username); put("password", password) })
                if (withTnc) put("tncFlag", 1)
            }.toString().toRequestBody(jsonMedia)

    internal val client: OkHttpClient get() = ApiHttp.client

    // --- Headers ---------------------------------------------------------

    /** Now as RFC 1123 GMT, which the API expects in its `date` header on every request. */
    internal fun rfc1123Date(): String =
        rfc1123Format.get()!!.format(System.currentTimeMillis())

    /** Headers every Kia call needs; [authedHeaders] adds sid/vinkey for session calls. */
    internal fun Request.Builder.apiHeaders(deviceId: String): Request.Builder = this
        .header("content-type", "application/json;charset=utf-8")
        .header("accept", "application/json")
        .header("accept-language", "en-US,en;q=0.9")
        .header("accept-charset", "utf-8")
        .header("apptype", "L")
        .header("appversion", "7.22.0")
        .header("clientid", CLIENT_ID)
        .header("clientuuid", uuid5FromDns(deviceId))
        .header("from", "SPA")
        .header("Host", BASE)
        .header("language", "0")
        .header("offset", gmtOffsetHours())
        .header("ostype", "iOS")
        .header("osversion", "15.8.5")
        .header("phonebrand", "iPhone")
        .header("secretkey", SECRET_KEY)
        .header("to", "APIGW")
        .header("tokentype", "A")
        .header("User-Agent", USER_AGENT)
        .header("date", rfc1123Date())
        .header("deviceid", deviceId)

    /** [apiHeaders] plus the session (`sid`) and car (`vinkey`) headers. */
    internal fun Request.Builder.authedHeaders(session: KiaSession, vehicle: KiaVehicleSummary): Request.Builder =
        apiHeaders(session.deviceId).header("sid", session.token).header("vinkey", vehicle.key)

    // --- Auth ------------------------------------------------------------

    /** Step 1: username/password. Returns a session, or an OTP challenge. */
    suspend fun authUser(
        username: String, password: String, deviceId: String, rmtoken: String?, pin: String?,
    ): KiaAuth = withContext(Dispatchers.IO) {
        val body = authUserBody(deviceId, username, password, withTnc = true)
        val req = Request.Builder().url(API + "prof/authUser").post(body).apiHeaders(deviceId)
            .apply { rmtoken?.let { header("rmtoken", it) } }
            .build()
        raw(req).use { resp ->
            val text = resp.body.string()
            val sid = resp.header("sid")
            if (sid != null) {
                // Prefer a freshly-issued rmtoken so a server-side rotation is persisted (else a full OTP re-login follows).
                val freshRmtoken = resp.header("rmtoken") ?: rmtoken
                return@withContext KiaAuth.LoggedIn(KiaSession(sid, freshRmtoken, deviceId, pin))
            }
            val payload = parseJson(text, resp.code).obj()?.get("payload")?.obj()
            val otpKey = payload?.get("otpKey")?.str()
            if (otpKey != null) {
                return@withContext KiaAuth.OtpRequired(
                    otpKey = otpKey,
                    xid = resp.header("xid").orEmpty(),
                    email = payload["email"]?.str(),
                    sms = payload["phone"]?.str(),
                    hasEmail = payload["hasEmail"]?.bool() == true,
                    hasSms = payload["hasPhone"]?.bool() == true,
                )
            }
            throw BlueLinkException(friendly(resp.code, text), code = resp.code)
        }
    }

    /** Step 2a: deliver the one-time code to "EMAIL" or "SMS". */
    suspend fun sendOtp(otpKey: String, notifyType: String, xid: String, deviceId: String) = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(API + "cmm/sendOTP")
            .post("{}".toRequestBody(jsonMedia))
            .apiHeaders(deviceId)
            .header("otpkey", otpKey).header("notifytype", notifyType).header("xid", xid)
            .build()
        call(req)
        Unit
    }

    // --- Vehicles --------------------------------------------------------

    /** Every vehicle on the account (ownr/gvl); entries without vehicleIdentifier are dropped; fuelType 4 = pure EV. */
    suspend fun vehicles(session: KiaSession): List<KiaVehicleSummary> = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(API + "ownr/gvl").get()
            .apiHeaders(session.deviceId).header("sid", session.token).build()
        val root = call(req)
        val list = root.path("payload", "vehicleSummary") as? JsonArray ?: JsonArray(emptyList())
        list.mapNotNull { e ->
            val o = e.obj() ?: return@mapNotNull null
            val id = o["vehicleIdentifier"]?.str() ?: return@mapNotNull null
            logAccountCar(o)
            val parsed = parseKiaVehicleSummary(o) ?: return@mapNotNull null
            AppLog.log("Kia car summary: mileage ${if (parsed.odometer != null) "found" else "not sent"}")
            // Head-unit descriptors (GitHub #20): trim-level values, like the paint line; they also ride
            // the Vehicle slice logs via generation/modelYear once carried onto the Vehicle.
            AppLog.log("Kia head unit: genType=${parsed.genType ?: "none"}, generation=${parsed.generation ?: "none"}, headUnitType=${parsed.headUnitType ?: "none"}, headUnitName=${parsed.headUnitName ?: "none"}, modelYear=${parsed.year ?: "none"}")
            parsed
        }
    }

    // --- Status / location ----------------------------------------------

    /** Fetch status via cmm/gvi; EVs also get [chargeTargets] best-effort, so its failure doesn't blank the status. */
    suspend fun status(session: KiaSession, vehicle: KiaVehicleSummary): VehicleStatus? = withContext(Dispatchers.IO) {
        val info = fetchInfo(session, vehicle) ?: return@withContext null
        // Everything cmm/gvi sent: the status, and the vehicle details and maintenance asked for alongside it.
        val parsed = parseStatus(info).copy(reported = ReportedFacts.flatten(info))
        // Charge limits live on a separate endpoint (cmm/gvi omits targetSOC).
        val ev = parsed.evStatus
        if (ev == null) parsed
        else {
            val targets = suspendRunCatching { chargeTargets(session, vehicle) }.getOrNull()
            if (targets == null) parsed else parsed.copy(evStatus = ev.copy(reservChargeInfos = targets))
        }
    }

    /** Just the GPS position: [status]'s fetch without the charge-targets round-trip. */
    suspend fun location(session: KiaSession, vehicle: KiaVehicleSummary): VehicleLocation? =
        fetchInfo(session, vehicle)?.let { parseStatus(it).vehicleLocation }

    /** cmm/gvi fetch opting into location + vehicleStatus only; returns vehicleInfoList's first object or null. */
    internal suspend fun fetchInfo(session: KiaSession, vehicle: KiaVehicleSummary): JsonObject? = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("vehicleConfigReq", vehicleConfigRequest(seatProbe = DiagSettings.seatProbe))
            put("vehicleInfoReq", buildJsonObject {
                put("drivingActivty", "0"); put("dtc", "1"); put("enrollment", "1")
                put("functionalCards", "0"); put("location", "1"); put("vehicleStatus", "1"); put("weather", "0")
            })
            put("vinKey", buildJsonArray { add(JsonPrimitive(vehicle.key)) })
        }.toString().toRequestBody(jsonMedia)
        val req = Request.Builder().url(API + "cmm/gvi").post(body)
            .authedHeaders(session, vehicle).build()
        val root = call(req)
        (root.path("payload", "vehicleInfoList") as? JsonArray)?.firstOrNull()?.obj()
    }

    /**
     * Read AC/DC charge limits from evc/gts (payload.targetSOClist). Levels of 0
     * mean "not reported yet" per the community client, so they're skipped.
     */
    internal fun chargeTargets(session: KiaSession, vehicle: KiaVehicleSummary): ReservChargeInfos? {
        val req = Request.Builder().url(API + "evc/gts").get()
            .authedHeaders(session, vehicle).build()
        val list = call(req).path("payload", "targetSOClist") as? JsonArray ?: return null
        val targets = list.mapNotNull { e ->
            val o = e.obj() ?: return@mapNotNull null
            val plug = o["plugType"]?.int() ?: return@mapNotNull null
            val level = o["targetSOClevel"]?.int() ?: return@mapNotNull null
            if (level == 0) null else TargetSOC(plug, level)
        }
        return if (targets.isEmpty()) null else ReservChargeInfos(targets)
    }

    /** Force the car to report fresh status (async; returns when accepted). */
    suspend fun forceRefresh(session: KiaSession, vehicle: KiaVehicleSummary) = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(API + "rems/rvs")
            .post(buildJsonObject { put("requestType", 0) }.toString().toRequestBody(jsonMedia))
            .authedHeaders(session, vehicle).build()
        call(req)
        Unit
    }

    // --- Commands --------------------------------------------------------

    suspend fun lock(session: KiaSession, v: KiaVehicleSummary) = getCommand("rems/door/lock", session, v)

    suspend fun unlock(session: KiaSession, v: KiaVehicleSummary) = getCommand("rems/door/unlock", session, v)

    suspend fun stopClimate(session: KiaSession, v: KiaVehicleSummary) = getCommand("rems/stop", session, v)

    suspend fun stopCharge(session: KiaSession, v: KiaVehicleSummary) = getCommand("evc/cancel", session, v)

    /** Start charging. chargeRatio is fixed at 100; limits are set via [setChargeTargets]. */
    suspend fun startCharge(session: KiaSession, v: KiaVehicleSummary) = withContext(Dispatchers.IO) {
        postCommand("evc/charge", session, v, buildJsonObject { put("chargeRatio", 100) })
    }

    /** Set AC and DC charge targets (percent) together; the endpoint can't update just one. plugType 0 = DC, 1 = AC. */
    suspend fun setChargeTargets(session: KiaSession, v: KiaVehicleSummary, ac: Int, dc: Int) = withContext(Dispatchers.IO) {
        postCommand(
            "evc/sts", session, v,
            buildJsonObject {
                put("targetSOClist", buildJsonArray {
                    add(buildJsonObject { put("plugType", 0); put("targetSOClevel", dc) })
                    add(buildJsonObject { put("plugType", 1); put("targetSOClevel", ac) })
                })
            },
        )
    }

    /** A no-body GET command (lock/unlock/stop); only success or failure matters. */
    internal suspend fun getCommand(path: String, session: KiaSession, v: KiaVehicleSummary) = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(API + path).get().authedHeaders(session, v).build()
        call(req)
        Unit
    }

    /** A JSON-body POST command; synchronous, so callers wrap it in withContext(Dispatchers.IO). */
    internal fun postCommand(path: String, session: KiaSession, v: KiaVehicleSummary, body: JsonObject) {
        postCommandForReply(path, session, v, body)
    }

    /** [postCommand] that hands back Kia's reply, for the one command that logs what came back. */
    internal fun postCommandForReply(path: String, session: KiaSession, v: KiaVehicleSummary, body: JsonObject): JsonElement {
        val req = Request.Builder().url(API + path)
            .post(body.toString().toRequestBody(jsonMedia)).authedHeaders(session, v).build()
        return call(req)
    }

    // --- Plumbing --------------------------------------------------------

    /** Runs [request]: non-2xx and Kia's in-band errors throw; an expired session surfaces as 401 so the repository re-authenticates with the rmtoken. */
    internal fun call(request: Request): JsonElement = executeJson(client, json, request, ::friendly) { root, req, httpCode ->
        val status = root.path("status")
        val statusCode = status.path("statusCode").int()
        if (statusCode != null && statusCode != 0) {
            val errorType = status.path("errorType").int()
            val errorCode = status.path("errorCode").int()
            if (statusCode == 1 && errorType == 1 && (errorCode == 1003 || errorCode == 1005)) {
                throw BlueLinkException("Kia session expired", code = 401)
            }
            val msg = status.path("errorMessage").str() ?: "Kia request failed (error $errorCode)"
            AppLog.log("ERROR ${req.method} ${req.url.encodedPath}: $msg")
            throw BlueLinkException(msg, code = httpCode)
        }
    }

    internal fun raw(request: Request): Response = client.newCall(request).execute()

    internal fun friendly(code: Int, body: String): String =
        friendlyFailure(json, body, "Kia", code) { obj ->
            (obj.path("status", "errorMessage") ?: obj["errorMessage"])?.str()
        }

    /** Parse a body as JSON; a non-JSON body (WAF page, gateway 5xx) becomes a [BlueLinkException], not a crash. */
    internal fun parseJson(text: String, code: Int): JsonElement =
        parseJsonOrThrow(json, text, code, friendly(code, text))

    /** RFC 4122 v5 (name-based, SHA-1) UUID in the DNS namespace - matches the iOS app. */
    internal fun uuid5FromDns(name: String): String {
        val namespace = byteArrayOf(
            0x6b, 0xa7.toByte(), 0xb8.toByte(), 0x10, 0x9d.toByte(), 0xad.toByte(), 0x11, 0xd1.toByte(),
            0x80.toByte(), 0xb4.toByte(), 0x00, 0xc0.toByte(), 0x4f, 0xd4.toByte(), 0x30, 0xc8.toByte(),
        )
        val md = MessageDigest.getInstance("SHA-1")
        md.update(namespace)
        md.update(name.toByteArray(Charsets.UTF_8))
        val h = md.digest()
        h[6] = ((h[6].toInt() and 0x0f) or 0x50).toByte() // version 5
        h[8] = ((h[8].toInt() and 0x3f) or 0x80).toByte() // variant
        val hex = h.take(16).joinToString("") { "%02x".format(it) }
        return "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-" +
            "${hex.substring(16, 20)}-${hex.substring(20, 32)}"
    }
}

/**
 * The vehicleConfigReq block of the status request. The seat probe also asks for the feature
 * section: Kia returns seat climate data only with seatHeatCoolOption AND vehicleFeature at "1"
 * (noted by two independent US clients), and the probe logs whatever comes back.
 */
/**
 * One Kia account vehicle summary to the app's record, or null without an id. Pure, so the field
 * mapping is unit-testable (the head-unit descriptors came from a real account payload, #20).
 */
internal fun parseKiaVehicleSummary(o: JsonObject): KiaVehicleSummary? {
    val id = o["vehicleIdentifier"]?.str() ?: return null
    // The odometer: Kia lists it as the summary's mileage (it was never read, so Kia drivers saw no odometer at all).
    val mileage = (o["mileage"] ?: o["odometer"])?.str()?.takeIf { it.isNotBlank() && it != "0" }
    return KiaVehicleSummary(
        id = id,
        name = vehicleDisplayName(o["nickName"]?.str(), o["modelName"]?.str(), id),
        model = o["modelName"]?.str()?.takeIf { it.isNotBlank() } ?: "Kia",
        key = o["vehicleKey"]?.str().orEmpty(),
        isEv = o["fuelType"]?.int() == 4,
        colour = paintOf(o).colour,
        trim = paintOf(o).trim,
        odometer = mileage,
        year = o["modelYear"]?.str()?.toIntOrNull(),
        generation = o["generation"]?.str()?.takeIf { it.isNotBlank() },
        genType = o["genType"]?.str()?.takeIf { it.isNotBlank() },
        headUnitType = o["headUnitType"]?.str()?.takeIf { it.isNotBlank() },
        headUnitName = o["headUnitName"]?.str()?.takeIf { it.isNotBlank() },
    )
}

internal fun vehicleConfigRequest(seatProbe: Boolean): JsonObject = buildJsonObject {
    put("airTempRange", "0"); put("maintenance", "1")
    put("seatHeatCoolOption", if (seatProbe) "1" else "0")
    put("vehicle", "1"); put("vehicleFeature", if (seatProbe) "1" else "0")
}

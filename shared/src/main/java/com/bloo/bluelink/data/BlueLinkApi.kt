package com.bloo.bluelink.data

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import com.bloo.bluelink.rethrowIfCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import com.bloo.bluelink.suspendRunCatching

private const val ApiRetryDelayMs = 1500L

/** The endpoint and client values a brand's API reads from its [Brand], shared by the US and Canada clients. */
interface BrandEndpoints {
    val brand: Brand
    val baseUrl: String get() = brand.baseUrl
    val host: String get() = brand.host
    val clientId: String get() = brand.clientId
    val clientSecret: String get() = brand.clientSecret
}

/**
 * Thin client over the Hyundai/Genesis Blue Link US API; paths and headers come from the community projects
 * referenced in [Models].
 */
class BlueLinkApi(override val brand: Brand = Brand.HYUNDAI) : BrandEndpoints {
    companion object {
        // The okhttp UA for authenticated calls, Postman's for the OAuth token endpoints (as the reference clients observed).
        const val UA_OKHTTP = "okhttp/3.12.0"
        const val UA_POSTMAN = "PostmanRuntime/7.26.10"

    }

    internal val json get() = ApiHttp.json

    internal val client: OkHttpClient get() = ApiHttp.client

    // JSON for most commands, form-urlencoded for lock/unlock ([formCommand]); the server rejects the wrong one.
    internal val jsonMedia = "application/json".toMediaType()

    internal val formMedia = "application/x-www-form-urlencoded".toMediaType()

    // --- Auth ------------------------------------------------------------

    /** Exchange a username/password for a fresh access+refresh token pair. */
    suspend fun login(username: String, password: String): TokenResponse = execute {
        val body = json.encodeToString(
            JsonObject.serializer(),
            buildJsonObject {
                put("username", JsonPrimitive(username))
                put("password", JsonPrimitive(password))
            }
        ).toRequestBody(jsonMedia)
        json.decodeFromString(TokenResponse.serializer(), call(tokenRequest("/v2/ac/oauth/token", body)))
    }

    /** Exchange a refresh token for a new access token. */
    suspend fun refresh(refreshToken: String): TokenResponse = execute {
        val body = json.encodeToString(
            JsonObject.serializer(),
            buildJsonObject {
                put("refresh_token", JsonPrimitive(refreshToken))
            }
        ).toRequestBody(jsonMedia)
        json.decodeFromString(TokenResponse.serializer(), call(tokenRequest("/v2/ac/oauth/token/refresh", body)))
    }

    /** POST to an OAuth token endpoint with the client_id/secret + Postman UA headers it expects. */
    private fun tokenRequest(path: String, body: okhttp3.RequestBody): Request = Request.Builder()
        .url("$baseUrl$path")
        .post(body)
        .header("Content-Type", "application/json")
        .header("client_id", clientId)
        .header("client_secret", clientSecret)
        .header("User-Agent", UA_POSTMAN)
        .build()

    // --- Vehicles --------------------------------------------------------

    /** Fetch every car enrolled on this account. */
    suspend fun vehicles(accessToken: String, username: String): List<Vehicle> = execute {
        val request = Request.Builder()
            .url("$baseUrl/ac/v2/enrollment/details/$username")
            .get()
            .header("access_token", accessToken)
            .header("client_id", clientId)
            .header("Host", host)
            .header("User-Agent", UA_OKHTTP)
            .header("payloadGenerated", "20200226171938")
            .header("includeNonConnectedVehicles", "Y")
            .build()
        val body = call(request)
        // Cold-start diagnostic: times decode + map separately from call()'s network timing.
        val decodeStartedAt = System.currentTimeMillis()
        // One parse for the typed decode, the paint map and the field-name log (it used to be four).
        val root = json.parseToJsonElement(body)
        val parsed = json.decodeFromJsonElement(EnrollmentResponse.serializer(), root)
        val paints = paintByVin(root)
        val seatCaps = seatCapabilitiesByVin(root)
        val vehicles = parsed.enrolledVehicleDetails.map { it.vehicleDetails.toVehicle(brand) }
            .map { v -> paints[v.vin]?.let { v.copy(model = modelWithName(v.model, it.model), colour = it.colour, trim = it.trim) } ?: v }
            .map { v -> seatCaps[v.vin]?.let { v.copy(seatCapability = it) } ?: v }
        logVehicleFieldNames(root)
        val decodeMs = System.currentTimeMillis() - decodeStartedAt
        if (decodeMs > 200) {
            AppLog.log("BlueLinkApi.vehicles(): decode + map took ${decodeMs}ms")
        }
        vehicles
    }

    // --- Commands --------------------------------------------------------

    /** Fetch status; [refresh] sets the REFRESH header to poll the car live (slower, rate limited) instead of the server cache. */
    suspend fun status(token: String, username: String, pin: String, v: Vehicle, refresh: Boolean): VehicleStatus? =
        execute {
            val request = baseRequest("/ac/v2/rcs/rvs/vehicleStatus", token, username, pin, v)
                .get()
                .header("REFRESH", refresh.toString())
                .build()
            val body = call(request)
            // One parse for all three readers: the EV probe, the reported-facts map and the typed decode.
            val root = json.parseToJsonElement(body)
            val raw = (root as? JsonObject)?.get("vehicleStatus") as? JsonObject
            // Diagnostic (see ChargingPowerProbe): while the car reports it is charging, log its EV fields that look like power. Never fails the read.
            suspendRunCatching {
                val ev = raw?.get("evStatus")
                if ((ev as? JsonObject)?.get("batteryCharge")?.jsonPrimitive?.booleanOrNull == true) {
                    logChargingPowerFieldsOnce("Blue Link US", ev)
                }
            }
            json.decodeFromJsonElement(VehicleStatusResponse.serializer(), root).vehicleStatus?.copy(reported = ReportedFacts.flatten(raw))
        }

    /** Fetch the car's last-known GPS fix via the dedicated (rate-limited) findMyCar endpoint. */
    suspend fun location(token: String, username: String, pin: String, v: Vehicle): GeoLocation? =
        execute {
            val request = baseRequest("/ac/v2/rcs/rfc/findMyCar", token, username, pin, v)
                .get()
                .build()
            val parsed = json.decodeFromString(VehicleLocationResponse.serializer(), call(request))
            val coord = parsed.coord
            val lat = coord?.lat
            val lon = coord?.lon
            if (lat != null && lon != null) GeoLocation(lat, lon, parsed.speed?.value) else null
        }

    /** Recent drives with EV energy breakdowns; ported from the community client's _get_ev_trip_details. */
    suspend fun tripDetails(token: String, username: String, pin: String, v: Vehicle): List<EvTrip> =
        execute {
            val request = baseRequest("/ac/v2/ts/alerts/maintenance/evTripDetails", token, username, pin, v)
                .header("userId", username)
                .get()
                .build()
            json.decodeFromString(EvTripDetailsResponse.serializer(), call(request)).tripdetails
        }

    /** Lock the doors: "rdo/off" locks (remote door operation off = secured). Returns the transaction id to follow, when the server gives one. */
    suspend fun lock(token: String, username: String, pin: String, v: Vehicle): String? =
        trackedFormCommand("/ac/v2/rcs/rdo/off", token, username, pin, v)

    /** Unlock the doors ("rdo/on" - see [lock] for the naming logic). Returns the transaction id to follow. */
    suspend fun unlock(token: String, username: String, pin: String, v: Vehicle): String? =
        trackedFormCommand("/ac/v2/rcs/rdo/on", token, username, pin, v)

    /**
     * What the server says became of a command ([tid] from its response): "SUCCESS", "ERROR", or something else while it is still
     * running (or null when the answer could not be read). The reference client's rmt/getRunningStatus.
     */
    suspend fun commandStatus(token: String, username: String, pin: String, v: Vehicle, tid: String): String? = execute {
        val request = baseRequest("/ac/v2/rmt/getRunningStatus", token, username, pin, v)
            .header("tid", tid)
            .header("login_id", username)
            .header("service_type", "REMOTE_POLL")
            .get()
            .build()
        runCatching { (json.parseToJsonElement(call(request)) as? JsonObject)?.get("status")?.let { (it as? JsonPrimitive)?.contentOrNull } }.getOrNull()
    }

    /** Flash the hazard lights (rcs/rhl/light). Hyundai/Genesis only. */
    suspend fun flashLights(token: String, username: String, pin: String, v: Vehicle) =
        jsonCommand("/ac/v2/rcs/rhl/light", token, username, pin, v)

    /** Flash the hazard lights and sound the horn. Reference client: rcs/rhl/hnl. */
    suspend fun hornAndLights(token: String, username: String, pin: String, v: Vehicle) =
        jsonCommand("/ac/v2/rcs/rhl/hnl", token, username, pin, v)

    suspend fun stopClimate(token: String, username: String, pin: String, v: Vehicle): String = execute {
        // Pure EVs use evc/fatc/stop; ICE and PHEVs (isEv false) use rcs/rsc/stop.
        val path = if (v.isEv) "/ac/v2/evc/fatc/stop" else "/ac/v2/rcs/rsc/stop"
        val request = baseRequest(path, token, username, pin, v)
            .post(ByteArray(0).toRequestBody(null))
            .build()
        call(request)
    }

    /** Start charging (EV). Real US endpoint: /ac/v2/evc/charge/start */
    suspend fun startCharge(token: String, username: String, pin: String, v: Vehicle): String = execute {
        val request = baseRequest("/ac/v2/evc/charge/start", token, username, pin, v)
            .post(ByteArray(0).toRequestBody(null))
            .build()
        call(request)
    }

    /** Stop charging (EV). Real US endpoint: /ac/v2/evc/charge/stop */
    suspend fun stopCharge(token: String, username: String, pin: String, v: Vehicle): String = execute {
        val request = baseRequest("/ac/v2/evc/charge/stop", token, username, pin, v)
            .post(ByteArray(0).toRequestBody(null))
            .build()
        call(request)
    }

    /** Form-urlencoded `userName=...&vin=...` command (lock/unlock). */
    internal suspend fun formCommand(path: String, token: String, username: String, pin: String, v: Vehicle): String = execute {
        val form = "userName=$username&vin=${v.vin}".toRequestBody(formMedia)
        val request = baseRequest(path, token, username, pin, v)
            .post(form)
            .build()
        call(request)
    }

    /**
     * [formCommand], also reading the answer: an error the server puts in a 200's body ("errorCode", as the reference client checks)
     * fails the command, and the transaction id in its headers is returned, to follow with [commandStatus].
     */
    internal suspend fun trackedFormCommand(path: String, token: String, username: String, pin: String, v: Vehicle): String? = execute {
        val form = "userName=$username&vin=${v.vin}".toRequestBody(formMedia)
        val request = baseRequest(path, token, username, pin, v).post(form).build()
        client.newCall(request).execute().use { resp ->
            val text = resp.bodyWithSlowReadLog()
            if (!resp.isSuccessful) {
                val message = friendlyError(resp.code, text)
                AppLog.log("ERROR ${resp.code} ${request.method} ${request.url.encodedPath}: $message")
                throw BlueLinkException(message, code = resp.code)
            }
            val body = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            if (body != null && body["errorCode"] != null) {
                val message = friendlyError(resp.code, text)
                AppLog.log("ERROR in a 200 answer ${request.url.encodedPath}: code ${body["errorCode"]}, $message")
                throw BlueLinkException(message, code = resp.code, carRefused = true)
            }
            val tid = listOf("tmsTid", "transactionId", "Xid").firstNotNullOfOrNull { resp.header(it) }
            AppLog.log("Command ${request.url.encodedPath}: taken by the server, ${if (tid != null) "following its transaction" else "no transaction id to follow"}")
            tid
        }
    }

    /** [formCommand]'s payload as JSON: the horn/lights endpoints reject form bodies. */
    internal suspend fun jsonCommand(path: String, token: String, username: String, pin: String, v: Vehicle): String = execute {
        val body = json.encodeToString(
            JsonObject.serializer(),
            buildJsonObject {
                put("userName", JsonPrimitive(username))
                put("vin", JsonPrimitive(v.vin))
            },
        ).toRequestBody(jsonMedia)
        val request = baseRequest(path, token, username, pin, v)
            .post(body)
            .build()
        call(request)
    }

    /** The header set every authenticated command needs; the caller adds method and body. */
    internal fun baseRequest(
        path: String, token: String, username: String, pin: String, v: Vehicle,
    ): Request.Builder = Request.Builder()
        .url("$baseUrl$path")
        .header("access_token", token)
        // Some endpoints (findMyCar, fatc) validate `accessToken`/`clientSecret` too, as the reference client sends.
        .header("accessToken", token)
        .header("client_id", clientId)
        .header("clientSecret", clientSecret)
        .header("accept", "application/json, text/plain, */*")
        .header("accept-language", "en-US,en;q=0.9")
        .header("Host", host)
        .header("User-Agent", UA_OKHTTP)
        .header("registrationId", v.regId)
        .header("gen", v.generation)
        .header("vin", v.vin)
        .header("APPCLOUD-VIN", v.vin)
        .header("username", username)
        .header("blueLinkServicePin", pin)
        .header("offset", gmtOffsetHours())
        .header("Language", "0")
        .header("language", "0")
        .header("to", "ISS")
        .header("encryptFlag", "false")
        .header("from", "SPA")
        .header("brandIndicator", v.brandIndicator.ifBlank { brand.code })

    // --- Plumbing --------------------------------------------------------

    /**
     * Like [call], but retries once after a short pause when the server returns a transient 5xx.
     * Used for HVAC, where Hyundai occasionally 502s a valid call.
     */
    internal suspend fun callWithRetry(request: Request): String {
        return try {
            call(request)
        } catch (e: BlueLinkException) {
            val transient = e.code != null && e.code in 500..599
            if (!transient) throw e
            AppLog.log("Retrying ${request.method} ${request.url.encodedPath} after ${e.code}…")
            delay(ApiRetryDelayMs)
            call(request)
        } catch (t: Throwable) {
            // An unframeable body means the connection is suspect; retry GETs only (a POST could fire twice).
            if (ResponseFraming.isFramingFailure(t)) {
                ResponseFraming.retryOnceOnFreshConnection(request) { call(it) }
            } else {
                throw t
            }
        }
    }

    /** Executes [request] synchronously (off main, via [execute]) and returns the body text. */
    internal fun call(request: Request): String {
        // The logging interceptor's time covers headers only; the body read is timed here.
        client.newCall(request).execute().use { resp ->
            val text = resp.bodyWithSlowReadLog()
            if (!resp.isSuccessful) {
                val message = friendlyError(resp.code, text)
                AppLog.log("ERROR ${resp.code} ${request.method} ${request.url.encodedPath}: $message")
                throw BlueLinkException(message, code = resp.code)
            }
            return text
        }
    }

    /** Pull the human-readable message out of Blue Link's JSON error envelope. */
    internal fun friendlyError(code: Int, body: String): String {
        val message = runCatching {
            json.parseToJsonElement(body).let { el ->
                (el as? JsonObject)?.let { obj ->
                    // Normalise per key before `?:` so a "null" literal falls through to errorSubMessage.
                    fun field(key: String): String? =
                        (obj[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it != "null" }
                    field("errorMessage") ?: field("errorSubMessage")
                }
            }
        }.getOrNull()
        return message?.takeIf { it.isNotBlank() } ?: "Request failed (HTTP $code)"
    }

    /** Runs [block] on IO and wraps any non-[BlueLinkException] in one, so callers handle one exception type. */
    internal suspend fun <T> execute(block: suspend () -> T): T {
        // Logs a slow hop onto IO (a starved dispatcher would otherwise hide here).
        val dispatchStartedAt = System.currentTimeMillis()
        return withContext(Dispatchers.IO) {
            val dispatchMs = System.currentTimeMillis() - dispatchStartedAt
            if (dispatchMs > 500) {
                AppLog.log("BlueLinkApi: dispatch onto Dispatchers.IO took ${dispatchMs}ms")
            }
            try {
                block()
            } catch (e: BlueLinkException) {
                throw e
            } catch (e: Exception) {
                // A cancelled coroutine is not a network error: let it unwind as itself.
                rethrowIfCancellation(e)
                throw BlueLinkException(e.message ?: "Network error", e)
            }
        }
    }
}

/** Flattens [VehicleDetails] into a [Vehicle]; missing generation defaults to "3" (modern, see isGen5W), isEv means evStatus "E". */
private fun VehicleDetails.toVehicle(brand: Brand): Vehicle = Vehicle(
    vin = vin,
    modelYear = modelYear,
    regId = regid,
    name = vehicleDisplayName(nickName, modelName, vin),
    model = listOfNotNull(modelYear, modelName).joinToString(" ").ifBlank { brand.label },
    // A missing generation is the modern head unit (see Vehicle.isGen5W): "2" here made every car with no generation read as Gen5W.
    generation = vehicleGeneration ?: "3",
    brandIndicator = brandIndicator ?: "",
    isEv = evStatus.equals("E", ignoreCase = true),
    odometer = odometer,
)

/** Logs which fields the account lists for its cars (names only, never values). Best effort. */
private fun logVehicleFieldNames(root: JsonElement) {
    val names = runCatching {
        val cars = root.jsonObject["enrolledVehicleDetails"]?.jsonArray ?: return
        cars.mapNotNull { (it as? JsonObject)?.get("vehicleDetails") as? JsonObject }
            .flatMap { it.keys }
            .toSortedSet()
    }.getOrNull() ?: return
    if (names.isNotEmpty()) AppLog.log("Account vehicle fields (names only): ${names.joinToString()}")
    // What the account may do with each car (subscription, package, enrolment, shared-key role), values only where they are a short
    // status word: a shared-key driver without the remote package had the server take commands the car never ran, and these say why.
    runCatching {
        val cars = root.jsonObject["enrolledVehicleDetails"]?.jsonArray ?: return@runCatching
        cars.mapNotNull { (it as? JsonObject)?.get("vehicleDetails") as? JsonObject }.forEachIndexed { i, o ->
            val access = accessFields(o)
            if (access.isNotEmpty()) AppLog.log("Account car ${i + 1} access: ${access.joinToString()}")
        }
    }
    // Colour and trim are not private (logged without the VIN).
    paintByVin(root).values.forEach { AppLog.log("Account vehicle paint: colour=${it.colour ?: "none"}, code=${it.colourCode ?: "none"}, trim=${it.trim ?: "none"}, model=${it.model ?: "none"}") }
}

/** Each enrolled car's paint colour and trim by VIN, read straight off the already-parsed enrolment tree (the typed model does not carry them). */
private fun paintByVin(root: JsonElement): Map<String, VehiclePaint> = runCatching {
    val cars = root.jsonObject["enrolledVehicleDetails"]?.jsonArray ?: return emptyMap()
    cars.mapNotNull { (it as? JsonObject)?.get("vehicleDetails") as? JsonObject }
        .mapNotNull { o -> o["vin"]?.let { (it as? JsonPrimitive)?.content }?.let { it to paintOf(o) } }
        .toMap()
}.getOrDefault(emptyMap())

/** The seat capability each car's details lists, keyed by VIN; empty when none says anything (see [seatCapabilityOf]). */
private fun seatCapabilitiesByVin(root: JsonElement): Map<String, SeatCapability> = runCatching {
    val cars = root.jsonObject["enrolledVehicleDetails"]?.jsonArray ?: return emptyMap()
    cars.mapNotNull { (it as? JsonObject)?.get("vehicleDetails") as? JsonObject }
        .mapNotNull { o -> o["vin"]?.let { (it as? JsonPrimitive)?.content }?.let { vin -> seatCapabilityOf(o)?.let { vin to it } } }
        .toMap()
}.getOrDefault(emptyMap())

/**
 * What one car's details say about its seats and wheel, or null when it says nothing. Hyundai/Genesis US lists
 * `seatConfigurations.seatConfigs` entries of {heatingCapable, ventCapable, supportedLevels, seatLocationID} --
 * locations 1/2 the front pair, 3/4 the rear pair -- plus `steeringWheelHeatCapable`. The supported levels are
 * the same codes the commands use (6-8 heat, 3-5 cool), so they are read as well as the explicit flags.
 */
internal fun seatCapabilityOf(details: JsonObject): SeatCapability? = runCatching {
    fun text(o: JsonObject, key: String): String? = (o[key] as? JsonPrimitive)?.contentOrNull
    fun saysYes(o: JsonObject, key: String): Boolean = text(o, key).equals("YES", ignoreCase = true)
    val configs = ((details["seatConfigurations"] as? JsonObject)?.get("seatConfigs") as? kotlinx.serialization.json.JsonArray)
        ?.mapNotNull { it as? JsonObject }.orEmpty()
    val byLocation = configs.mapNotNull { c -> text(c, "seatLocationID")?.trim()?.toIntOrNull()?.let { it to c } }.toMap()
    fun levels(o: JsonObject): Set<Int> =
        text(o, "supportedLevels").orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
    fun heat(loc: Int): Boolean = byLocation[loc]?.let { saysYes(it, "heatingCapable") || levels(it).any { l -> l in 6..8 } } == true
    fun cool(loc: Int): Boolean = byLocation[loc]?.let { saysYes(it, "ventCapable") || levels(it).any { l -> l in 3..5 } } == true
    val wheel = saysYes(details, "steeringWheelHeatCapable")
    if (byLocation.isEmpty() && !wheel) return null
    SeatCapability(
        driverHeat = heat(1), driverCool = cool(1),
        passHeat = heat(2), passCool = cool(2),
        rearLeftHeat = heat(3), rearLeftCool = cool(3),
        rearRightHeat = heat(4), rearRightCool = cool(4),
        wheel = wheel,
    )
}.getOrNull()

private val ACCESS_KEY = Regex("(?i)(status|subscri|package|enrol|usertype|shared|owner|role|access|remote|service|plan|category|type|term)")
private val PRIVATE_KEY = Regex("(?i)(vin|regid|nick|name|email|phone|mobile|address|id$|date|time|number|token|code)")

/**
 * The access-related fields of one car's enrolment entry as "key=value", for the log: a key that names access or subscription, never
 * one that identifies the car or the person, and only short values (a status word, not free text). One level down too, for package
 * lists ("packageDetails[0].displayCategory=Remote").
 */
internal fun accessFields(o: JsonObject, prefix: String = ""): List<String> = buildList {
    for ((key, value) in o) {
        if (PRIVATE_KEY.containsMatchIn(key)) continue
        when (value) {
            is JsonPrimitive -> if (ACCESS_KEY.containsMatchIn(key)) {
                val v = value.content
                if (v.length <= 24 && v.none { it == '@' }) add("$prefix$key=$v")
            }
            is JsonObject -> if (prefix.isEmpty() && ACCESS_KEY.containsMatchIn(key)) addAll(accessFields(value, "$key."))
            is kotlinx.serialization.json.JsonArray -> if (prefix.isEmpty() && ACCESS_KEY.containsMatchIn(key)) {
                value.take(6).forEachIndexed { i, item -> (item as? JsonObject)?.let { addAll(accessFields(it, "$key[$i].")) } }
            }
        }
    }
}

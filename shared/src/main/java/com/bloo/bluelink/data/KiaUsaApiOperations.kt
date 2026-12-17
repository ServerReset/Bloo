package com.bloo.bluelink.data

import com.bloo.bluelink.data.KiaUsaApi.Companion.API
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** The Kia US API's bigger operations, as extensions of [KiaUsaApi], kept out of the class so it stays readable. */

/** Step 2b: verify the code and finish login, producing a session. */
suspend fun KiaUsaApi.verifyOtpAndComplete(
    username: String, password: String, otpCode: String,
    otpKey: String, xid: String, deviceId: String, pin: String?,
): KiaSession = withContext(Dispatchers.IO) {
    // Verify the code -> sid + rmtoken.
    val verifyReq = Request.Builder().url(API + "cmm/verifyOTP")
        .post(buildJsonObject { put("otp", otpCode) }.toString().toRequestBody(jsonMedia))
        .apiHeaders(deviceId).header("otpkey", otpKey).header("xid", xid)
        .build()
    val (interimSid, rmtoken) = raw(verifyReq).use { resp ->
        val sid = resp.header("sid")
        val rm = resp.header("rmtoken")
        if (sid == null || rm == null) throw BlueLinkException("Invalid code - please try again.", code = resp.code)
        sid to rm
    }
    // Exchange for the final session id.
    val finishReq = Request.Builder().url(API + "prof/authUser")
        .post(authUserBody(deviceId, username, password, withTnc = false))
        .apiHeaders(deviceId).header("sid", interimSid).header("rmtoken", rmtoken)
        .build()
    // The finish exchange can rotate the rmtoken; prefer a fresh one so the rotation is persisted.
    val (finalSid, finalRmtoken) = raw(finishReq).use { resp ->
        val sid = resp.header("sid")
            ?: throw BlueLinkException(friendly(resp.code, resp.body.string()), code = resp.code)
        sid to (resp.header("rmtoken") ?: rmtoken)
    }
    KiaSession(finalSid, finalRmtoken, deviceId, pin)
}

/** Map cmm/gvi's vehicleInfoList[0] onto [VehicleStatus]; paths per KiaUvoApiUSA._update_vehicle_properties. */
internal fun KiaUsaApi.parseStatus(info: JsonObject): VehicleStatus {
    val vs = info.path("lastVehicleInfo", "vehicleStatusRpt", "vehicleStatus")
    val climate = vs.path("climate")
    val heat = climate.path("heatingAccessory")
    val doors = vs.path("doorStatus")
    // Kia reports the seats inside the climate block (climate.heatVentSeat, the same numbers the
    // command sends); the flat seatHeaterVentState is Hyundai's shape, read where a car sends it.
    val seats = seatStateSource(vs)
    seatStateLogOnChange(seatStateLog(seats, heat.path("steeringWheel").int()))
    // The seat-config probe (DiagSettings.seatProbe) asked for seat configuration: log exactly the seat-named fields
    // that came back, so a report shows whether Kia sends any, and in what shape.
    if (DiagSettings.seatProbe) {
        seatProbeLogOnChange("seat config probe: " + seatProbeLine(info))
    }
    val ev = vs.path("evStatus")
    val location = info.path("lastVehicleInfo", "location")
    val lat = location.path("coord", "lat").dbl()
    val lon = location.path("coord", "lon").dbl()

    // Windows: ICE cars report under windowOpen, EVs under evStatus.windowStatus.
    fun window(key: String, evKey: String): Int? =
        vs.path("windowOpen", key).int() ?: ev.path("windowStatus", evKey).int()

    if (ev.path("batteryCharge").flag() == true) logChargingPowerFieldsOnce("Kia USA", ev)
    val evStatus = if (ev == null) null else EvStatus(
        batteryCharge = ev.path("batteryCharge").flag(),
        batteryStatus = ev.path("batteryStatus").int(),
        batteryPlugin = ev.path("batteryPlugin").int(),
        drvDistance = electricRange(
            ev.path("drvDistance", "0", "rangeByFuel", "totalAvailableRange")
                ?: ev.path("drvDistance", "0", "rangeByFuel", "evModeRange"),
        ),
        // Current-plug estimate, then AC/DC estimates, all in minutes.
        remainTime2 = remainingChargeTime(
            atc = ev.path("remainChargeTime", "0", "timeInterval", "value").dbl(),
            etc1 = ev.path("remainChargeTime", "0", "etc1", "value").dbl(),
            etc3 = ev.path("remainChargeTime", "0", "etc3", "value").dbl(),
        ),
    )

    return VehicleStatus(
        doorLock = vs.path("doorLock").flag(),
        airCtrlOn = climate.path("airCtrl").flag(),
        engine = vs.path("engine").flag(),
        defrost = climate.path(CarCommandIds.DEFROST).flag(),
        hoodOpen = doors.path("hood").flag(),
        trunkOpen = doors.path(CarCommandIds.TRUNK).flag(),
        doorOpen = DoorOpen(
            frontLeft = doors.path("frontLeft").int(), frontRight = doors.path("frontRight").int(),
            backLeft = doors.path("backLeft").int(), backRight = doors.path("backRight").int(),
        ),
        windowOpen = WindowOpen(
            frontLeft = window("frontLeft", "windowFL"), frontRight = window("frontRight", "windowFR"),
            backLeft = window("backLeft", "windowRL"), backRight = window("backRight", "windowRR"),
        ),
        tirePressureLamp = vs.path("tirePressure", "all").int()?.let { TirePressureLamp(tirePressureLampAll = it) },
        airTemp = climate.path("airTemp", "value").str()?.let { TempValue(it, climate.path("airTemp", "unit").int()) },
        battery = vs.path("batteryStatus", "stateOfCharge").int()?.let { Battery12V(batSoc = it) },
        steerWheelHeat = heat.path("steeringWheel").int(),
        sideBackWindowHeat = heat.path("rearWindow").int(),
        sideMirrorHeat = heat.path("sideMirror").int(),
        seatHeaterVentState = seats?.let { parsedSeatState(it) },
        washerFluidStatus = vs.path("washerFluidStatus").flag(),
        breakOilStatus = vs.path("breakOilStatus").flag(),
        smartKeyBatteryWarning = vs.path("smartKeyBatteryWarning").flag(),
        fuelLevel = vs.path("fuelLevel").int(),
        dte = vs.path("distanceToEmpty", "value").dbl()?.let { Dte(it, vs.path("distanceToEmpty", "unit").int()) },
        dateTime = vs.path("syncDate", "utc").str(),
        evStatus = evStatus,
        vehicleLocation = if (lat != null && lon != null) {
            VehicleLocation(coord = Coord(lat, lon), time = location.path("syncDate", "utc").str())
        } else null,
    )
}

private var lastSeatStateLog = ""

/** Logs [line] only when it differs from the last one, so a status poll every few seconds does not flood the report. */
private fun seatStateLogOnChange(line: String) {
    if (line == lastSeatStateLog) return
    lastSeatStateLog = line
    AppLog.log("Kia $line")
}

private var lastSeatProbeLog = ""

/** [seatStateLogOnChange] for the seat-config probe, kept apart so the two lines do not overwrite each other. */
private fun seatProbeLogOnChange(line: String) {
    if (line == lastSeatProbeLog) return
    lastSeatProbeLog = line
    AppLog.log("Kia $line")
}

/**
 * Every seat-named field in [info] as "path=value" (at most [limit]), for the seat-config probe: a report then shows
 * exactly what Kia returns for seats, and nothing else. A path counts when any of its segments names a seat -- or,
 * inside the configuration section, names a heat/cool/vent option, since Kia does not have to call it a seat.
 */
internal fun seatConfigPaths(info: JsonObject, limit: Int = 24): List<String> {
    val out = mutableListOf<String>()
    fun walk(path: String, el: JsonElement) {
        if (out.size >= limit) return
        when (el) {
            is JsonObject -> el.forEach { (k, v) -> walk(if (path.isEmpty()) k else "$path.$k", v) }
            is JsonArray -> el.forEachIndexed { i, v -> walk("$path[$i]", v) }
            else -> if (namesASeat(path)) out += "$path=" + el.toString().take(48)
        }
    }
    walk("", info)
    return out
}

/** Whether [path] names a seat anywhere, or a heat/cool/vent option inside `vehicleConfig` (the capability section). */
private fun namesASeat(path: String): Boolean {
    val segments = path.split('.')
    if (segments.any { it.contains("seat", ignoreCase = true) }) return true
    if (segments.firstOrNull() != "vehicleConfig") return false
    return segments.any { s -> listOf("heat", "cool", "vent").any { s.contains(it, ignoreCase = true) } }
}

/**
 * The field names in [el] as dotted paths (array entries as [i]), at most [limit] and never a value: what a probe report
 * needs when none of the fields was seat-named, so the shape is still readable.
 */
internal fun keyPaths(el: JsonElement, limit: Int = 30): List<String> {
    val out = mutableListOf<String>()
    fun walk(path: String, e: JsonElement) {
        if (out.size >= limit) return
        when (e) {
            is JsonObject -> e.forEach { (k, v) -> walk(if (path.isEmpty()) k else "$path.$k", v) }
            is JsonArray -> e.forEachIndexed { i, v -> walk("$path[$i]", v) }
            else -> out += path
        }
    }
    walk("", el)
    return out
}

/**
 * The seat probe's one log line: the seat-named fields with their values, or -- when Kia sent none -- the names of the
 * reply's fields (never a value), so a report tells a car with no seat data from a shape we did not recognise.
 */
internal fun seatProbeLine(info: JsonObject, limit: Int = 30): String {
    val seats = seatConfigPaths(info)
    if (seats.isNotEmpty()) return seats.joinToString(", ")
    // The configuration section keeps its own name in the path, so a report line reads where it came from.
    val config = info["vehicleConfig"]
    val names = if (config != null) keyPaths(config, limit).map { "vehicleConfig.$it" } else keyPaths(info, limit)
    return "no seat-named field; the reply's fields: " + (names.joinToString(", ").ifBlank { "none" })
}

/** What the car reports for its heated/vented seats and wheel, numbers only: whether a Gen 5W car reports them at all, and what a running command did. */
internal fun seatStateLog(seats: JsonObject?, wheel: Int?): String =
    if (seats == null) "seat states: car reports none; wheel=$wheel"
    else "seat states: " + seats.entries.joinToString(", ") { (k, v) ->
        // Kia's seats are nested objects ({heatVentType, heatVentLevel, ...}); Hyundai's are one number.
        val shown = (v as? JsonObject)?.entries?.joinToString(",") { (ik, iv) -> "$ik=${iv.toString().take(6)}" }
            ?: v.toString().take(12)
        "$k=$shown"
    } + "; wheel=$wheel"

/**
 * The raw seat object a Kia USA reply carries: Kia's own `climate.heatVentSeat`, or Hyundai's flat
 * `seatHeaterVentState` when a car still sends that. Null when the reply has neither.
 */
internal fun seatStateSource(vs: JsonElement?): JsonObject? {
    val o = vs as? JsonObject ?: return null
    return (o["seatHeaterVentState"] as? JsonObject)
        ?: ((o["climate"] as? JsonObject)?.get("heatVentSeat") as? JsonObject)
}

/**
 * The seats [seats] reports, as the app's levels. Kia's block is keyed by seat position and holds
 * the same numbers the command sends (type 1 = heat, 2 = cool; level 4 = high .. 2 = low); Hyundai's
 * flat block holds the heat state numbers directly. Each seat is read from whichever it has, so a
 * reply carrying both (or changing shape) loses nothing.
 */
internal fun parsedSeatState(seats: JsonObject): SeatHeaterVentState = SeatHeaterVentState(
    flSeatHeatState = seatReport(seats, "flSeatHeatState", "driverSeat"),
    frSeatHeatState = seatReport(seats, "frSeatHeatState", "passengerSeat"),
    rlSeatHeatState = seatReport(seats, "rlSeatHeatState", "rearLeftSeat"),
    rrSeatHeatState = seatReport(seats, "rrSeatHeatState", "rearRightSeat"),
)

/** One seat: the flat code where the reply has it, else Kia's {heatVentType, heatVentLevel}. */
private fun seatReport(seats: JsonObject, flatKey: String, nestedKey: String): Int? =
    seats.path(flatKey).int()
        ?: (seats[nestedKey] as? JsonObject)?.let {
            seatLevelFromApi(it.path("heatVentType").int(), it.path("heatVentLevel").int())
        }

/** The app's seat level (see [SeatLevel]) from Kia's heat/vent numbers; null when they name nothing known. */
internal fun seatLevelFromApi(type: Int?, level: Int?): Int? = when (type) {
    0 -> 0
    1 -> when (level) { 4 -> 8; 3 -> 7; 2 -> 6; else -> null }
    2 -> when (level) { 4 -> 5; 3 -> 4; 2 -> 3; else -> null }
    else -> null
}

/** Kia's heat/vent seat encoding (type 1 = heat, 2 = cool, 0 = off), as Kia's own app sends it. */
internal fun seatSettings(level: Int): JsonObject = when (level) {
    8 -> buildJsonObject { put("heatVentType", 1); put("heatVentLevel", 4); put("heatVentStep", 1) }
    7 -> buildJsonObject { put("heatVentType", 1); put("heatVentLevel", 3); put("heatVentStep", 2) }
    6 -> buildJsonObject { put("heatVentType", 1); put("heatVentLevel", 2); put("heatVentStep", 3) }
    5 -> buildJsonObject { put("heatVentType", 2); put("heatVentLevel", 4); put("heatVentStep", 1) }
    4 -> buildJsonObject { put("heatVentType", 2); put("heatVentLevel", 3); put("heatVentStep", 2) }
    3 -> buildJsonObject { put("heatVentType", 2); put("heatVentLevel", 2); put("heatVentStep", 3) }
    else -> buildJsonObject { put("heatVentType", 0); put("heatVentLevel", 1); put("heatVentStep", 0) }
}

/**
 * The climate start body. All four seats always go out, off ones included: Kia's own app sends
 * them that way (kia_uvo#718 sniffs it), and a seat left out keeps its old setting -- so an
 * all-off request would never turn the seats off.
 */
internal fun climateStartBody(req: ClimateRequest): JsonObject = buildJsonObject {
    val tempValue: String = when {
        req.tempF < 62 -> "LOW"
        req.tempF > 82 -> "HIGH"
        else -> req.tempF.toString()
    }
    put("remoteClimate", buildJsonObject {
        put("airTemp", buildJsonObject { put("unit", 1); put("value", tempValue) })
        put("airCtrl", true)
        put(CarCommandIds.DEFROST, req.defrost)
        // Kia's app sends it: no seat-heat warning is wanted.
        put("ventilationWarning", false)
        put("heatingAccessory", buildJsonObject {
            put("rearWindow", if (req.defrost) 1 else 0)
            put("sideMirror", if (req.defrost) 1 else 0)
            put("steeringWheel", if (req.steeringWheelHeat.isOn) 1 else 0)
            // Unverified guess: assumes seatSettings' inverted steps (lower = more heat). If Low/High read swapped, flip this.
            put(
                "steeringWheelStep",
                when (req.steeringWheelHeat) {
                    WheelHeatLevel.HIGH -> 1
                    WheelHeatLevel.LOW -> 2
                    WheelHeatLevel.OFF -> 0
                },
            )
        })
        put("ignitionOnDuration", buildJsonObject { put("unit", 4); put("value", req.durationMinutes) })
        put("heatVentSeat", buildJsonObject {
            put("driverSeat", seatSettings(req.seatFrontLeft.apiValue))
            put("passengerSeat", seatSettings(req.seatFrontRight.apiValue))
            put("rearLeftSeat", seatSettings(req.seatRearLeft.apiValue))
            put("rearRightSeat", seatSettings(req.seatRearRight.apiValue))
        })
    })
}

/** Start climate. Temps outside 62-82°F are sent as "LOW"/"HIGH". */
suspend fun KiaUsaApi.startClimate(session: KiaSession, v: KiaVehicleSummary, req: ClimateRequest) = withContext(Dispatchers.IO) {
    val body = climateStartBody(req)
    val reply = postCommandForReply("rems/start", session, v, body)
    // The exact numbers sent (types, levels, steps) and the wheel/defrost fields: no names, no places, nothing private.
    val sent = (body["remoteClimate"] as? JsonObject)
    AppLog.log("Kia climate start body: heatVentSeat=" + (sent?.get("heatVentSeat") ?: "absent") + "; heatingAccessory=" + (sent?.get("heatingAccessory") ?: "absent") +
        "; airCtrl=" + sent?.get("airCtrl") + "; duration=" + sent?.get("ignitionOnDuration"))
    AppLog.log("Kia climate start reply: status=" + ((reply as? JsonObject)?.get("status")?.toString()?.take(200) ?: "none"))
    // Names only, never values: whether the seats went out with the command and which sections Kia's reply held, so a report can tell a car that
    // was never asked from one that was asked and ignored it (a Gen 5W car does not report its seats back).
    val anySeat = listOf(req.seatFrontLeft, req.seatFrontRight, req.seatRearLeft, req.seatRearRight)
        .any { it != SeatLevel.OFF }
    AppLog.log(
        "Kia climate start: seats " + (
            if (anySeat) "sent (driver ${req.seatFrontLeft.name}, passenger ${req.seatFrontRight.name}, " +
                "rear left ${req.seatRearLeft.name}, rear right ${req.seatRearRight.name})" else "sent (all off)"
        ) + "; reply sections: " + ((reply as? JsonObject)?.keys?.sorted()?.joinToString().orEmpty().ifBlank { "none" }),
    )
}

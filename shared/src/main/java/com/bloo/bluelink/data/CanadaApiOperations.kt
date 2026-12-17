package com.bloo.bluelink.data

import com.bloo.bluelink.data.CanadaApi.Companion.TEMP_RANGE_MODEL_YEAR
import com.bloo.bluelink.data.CanadaApi.Companion.TEMP_RANGE_NEW
import com.bloo.bluelink.data.CanadaApi.Companion.TEMP_RANGE_OLD
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** The Canada API's status parsing and climate command, as extensions of [CanadaApi], kept out of the class so it stays readable. */

/** Maps `result.status` onto [VehicleStatus] by walking the tree, with per-field null handling for the fields whose shape differs. */
internal fun CanadaApi.parseStatus(vs: JsonObject, modelYear: Int?): VehicleStatus {
    val ev = vs["evStatus"] as? JsonObject
    if (ev != null && ev["batteryCharge"].flag() == true) logChargingPowerFieldsOnce("Canada", ev)
    val evStatus = if (ev == null) null else EvStatus(
        batteryCharge = ev["batteryCharge"].flag(),
        batteryStatus = ev["batteryStatus"].int(),
        batteryPlugin = (ev["batteryPlugin"] ?: vs["batteryPlugin"]).int(),
        drvDistance = electricRange(
            // evStatus first, then top level: CA puts some EV fields under evStatus and some beside it.
            ev.path("drvDistance", "0", "rangeByFuel", "totalAvailableRange")
                ?: ev.path("drvDistance", "0", "rangeByFuel", "evModeRange")
                ?: vs.path("drvDistance", "0", "rangeByFuel", "totalAvailableRange")
                ?: vs.path("drvDistance", "0", "rangeByFuel", "evModeRange"),
            toMiles = { it.kmToMi() },
        ),
        remainTime2 = remainingChargeTime(
            atc = ev.path("remainTime2", "atc", "value").dbl(),
            etc1 = ev.path("remainTime2", "etc1", "value").dbl(),
            etc3 = ev.path("remainTime2", "etc3", "value").dbl(),
        ),
        // KNOWN GAP: reservChargeInfos (charge-limit targets) stays null for Canada; the status body doesn't carry them,
        // so limits are set-only. The read is believed to be evc/selsoc (community CA client's _get_charge_limits) but is
        // unverified; confirm it against a real account, merge it best-effort in status(), then enable reading.
    )
    return VehicleStatus(
        doorLock = vs["doorLock"].flag(),
        airCtrlOn = vs["airCtrlOn"].flag(),
        engine = vs["engine"].flag(),
        acc = vs["acc"].flag(),
        trunkOpen = vs["trunkOpen"].flag(),
        hoodOpen = vs["hoodOpen"].flag(),
        defrost = vs[CarCommandIds.DEFROST].flag(),
        doorOpen = (vs["doorOpen"] as? JsonObject)?.let {
            DoorOpen(it["frontLeft"].int(), it["frontRight"].int(), it["backLeft"].int(), it["backRight"].int())
        },
        windowOpen = (vs["windowOpen"] as? JsonObject)?.let {
            WindowOpen(it["frontLeft"].int(), it["frontRight"].int(), it["backLeft"].int(), it["backRight"].int())
        },
        tirePressureLamp = (vs["tirePressureLamp"] as? JsonObject)?.let {
            TirePressureLamp(
                tirePressureLampAll = it["tirePressureLampAll"].int(),
                tirePressureLampFL = it["tirePressureLampFL"].int(),
                tirePressureLampFR = it["tirePressureLampFR"].int(),
                tirePressureLampRL = it["tirePressureLampRL"].int(),
                tirePressureLampRR = it["tirePressureLampRR"].int(),
            )
        },
        // Canada reports km; the app holds miles internally, so convert here or km gets multiplied twice.
        dte = (vs["dte"] as? JsonObject)?.let { Dte(it["value"].dbl()?.kmToMi(), it["unit"].int()) },
        airTemp = (vs["airTemp"] as? JsonObject)?.let {
            val unit = it["unit"].int()
            // The setpoint comes hex-"H" encoded ([tempToHex]); decode to Celsius and keep unit 0, so degLabel keeps the half degree.
            TempValue(hexTempToC(it["value"]?.str(), unit, modelYear), unit)
        },
        battery = (vs["battery"] as? JsonObject)?.let { Battery12V(batSoc = it["batSoc"].int()) },
        evStatus = evStatus,
        dateTime = vs.path("lastStatusDate").str(),
        steerWheelHeat = vs["steerWheelHeat"].int(),
        sideBackWindowHeat = vs["sideBackWindowHeat"].int(),
        sideMirrorHeat = vs["sideMirrorHeat"].int(),
        seatHeaterVentState = seatStateFrom(vs),
        lowFuelLight = vs["lowFuelLight"].flag(),
        washerFluidStatus = vs["washerFluidStatus"].flag(),
        breakOilStatus = vs["breakOilStatus"].flag(),
        smartKeyBatteryWarning = vs["smartKeyBatteryWarning"].flag(),
        fuelLevel = vs["fuelLevel"].int(),
    )
}

/** Start climate / remote start; [ClimateRequest.tempF] is hex-encoded as the nearest Celsius half-degree ([tempToHex]). */
suspend fun CanadaApi.startClimate(
    session: CanadaSession, v: CanadaVehicleSummary, pAuth: String, req: ClimateRequest,
) = withContext(Dispatchers.IO) {
    val hexTemp = tempToHex(req.tempF, v.year)
    val anySeat = listOf(req.seatFrontLeft, req.seatFrontRight, req.seatRearLeft, req.seatRearRight)
        .any { it != SeatLevel.OFF }
    fun climateFields() = buildJsonObject {
        put("airCtrl", 1)
        put(CarCommandIds.DEFROST, req.defrost)
        // heating1 is a bundle selector (0/2/3/4), not a 0/1 toggle.
        put("heating1", if (req.steeringWheelHeat.isOn) 3 else 0)
        put("igniOnDuration", req.durationMinutes)
        put("airTemp", buildJsonObject {
            put("value", hexTemp)
            put("unit", 0)
            put("hvacTempType", if (v.isEv) 1 else 0)
        })
        // The same 0-8 seat codes the car reports (SEAT_STATUS), as kia_uvo passes them through and
        // BetterBlueKit maps its 1-3 UI levels onto 6-8 heat / 3-5 cool. The old 0-3 heat-only guess
        // sent "off" for medium heat and "low cool" for high heat, and lost cooling entirely.
        if (anySeat) {
            put("seatHeaterVentCMD", buildJsonObject {
                put("drvSeatOptCmd", canadaSeatCode(req.seatFrontLeft))
                put("astSeatOptCmd", canadaSeatCode(req.seatFrontRight))
                put("rlSeatOptCmd", canadaSeatCode(req.seatRearLeft))
                put("rrSeatOptCmd", canadaSeatCode(req.seatRearRight))
            })
        }
    }
    val path = if (v.isEv) "evc/rfon" else "rmtstrt"
    fun send(evBodyKey: String) {
        val body = if (v.isEv) {
            buildJsonObject { put("pin", session.pin.orEmpty()); put(evBodyKey, climateFields()) }
        } else {
            buildJsonObject { put("setting", climateFields()); put("pin", session.pin.orEmpty()) }
        }
        val request = Request.Builder().url(apiUrl + path)
            .post(body.toString().toRequestBody(jsonMedia)).commandHeaders(session, v.id, pAuth).build()
        call(request)
    }
    // The newest EVs (EV5, EV9, IONIQ 9) take their climate as "remoteControl" and reject "hvacInfo" (as the reference client sends
    // it); others take "hvacInfo", and one that rejects it as the wrong body (15109) is asked once more with "remoteControl".
    val newestEv = v.isEv && v.model.replace(" ", "").uppercase(Locale.US) in REMOTE_CONTROL_CLIMATE_MODELS
    if (newestEv) send("remoteControl")
    else try {
        send("hvacInfo")
    } catch (e: BlueLinkException) {
        if (!v.isEv || e.serverCode != "15109") throw e
        AppLog.log("Climate: the car rejected hvacInfo (15109), trying remoteControl")
        send("remoteControl")
    }
    Unit
}

/**
 * The seats a Canada status reports, as the app's 0-8 codes: the flat seatHeaterVentState, or --
 * on newer cars -- seatHeaterVentInfo keyed driver/assist (the reference reads both, one as the
 * fallback for the other). Null when the car reports neither.
 */
internal fun seatStateFrom(vs: JsonObject): SeatHeaterVentState? {
    (vs["seatHeaterVentState"] as? JsonObject)?.let {
        return SeatHeaterVentState(
            it["flSeatHeatState"].int(), it["frSeatHeatState"].int(),
            it["rlSeatHeatState"].int(), it["rrSeatHeatState"].int(),
        )
    }
    (vs["seatHeaterVentInfo"] as? JsonObject)?.let {
        return SeatHeaterVentState(
            it["drvSeatHeatState"].int(), it["astSeatHeatState"].int(),
            it["rlSeatHeatState"].int(), it["rrSeatHeatState"].int(),
        )
    }
    return null
}

/** Canada EVs whose climate request is "remoteControl" (model without spaces, upper case). */
private val REMOTE_CONTROL_CLIMATE_MODELS = setOf("EV5", "EV9", "IONIQ9")

/**
 * The seat code a Canada climate command carries for [level]: the car's own 0-8 code (the
 * reference's SEAT_STATUS), never a re-scaled one.
 */
internal fun canadaSeatCode(level: SeatLevel): Int = level.apiValue

/** °F to the API's hex index encoding ("0AH"); ported from KiaUvoApiCA get_index_into_hex_temp. */
internal fun CanadaApi.tempToHex(tempF: Int, modelYear: Int?): String {
    val celsius = fToC(tempF.toDouble())
    val table = if ((modelYear ?: TEMP_RANGE_MODEL_YEAR) >= TEMP_RANGE_MODEL_YEAR) TEMP_RANGE_NEW else TEMP_RANGE_OLD
    val rounded = Math.round(celsius * 2) / 2.0
    val clamped = rounded.coerceIn(table.first(), table.last())
    val index = table.indices.minByOrNull { kotlin.math.abs(table[it] - clamped) } ?: 0
    return Integer.toHexString(index).padStart(2, '0').uppercase(Locale.US) + "H"
}

/**
 * Inverse of [tempToHex]: "11H" to a Celsius string ("22.5"). Only unit-0 "H" values are encoded (per KiaUvoApiCA
 * get_hex_temp_into_index); anything else passes through for [degLabel].
 */
internal fun CanadaApi.hexTempToC(raw: String?, unit: Int?, modelYear: Int?): String? {
    if (raw == null) return null
    if (unit != 0 || !raw.endsWith("H")) return raw
    val index = raw.dropLast(1).toIntOrNull(16) ?: return raw
    val table = if ((modelYear ?: TEMP_RANGE_MODEL_YEAR) >= TEMP_RANGE_MODEL_YEAR) TEMP_RANGE_NEW else TEMP_RANGE_OLD
    val celsius = table.getOrNull(index) ?: return raw
    return if (celsius % 1.0 == 0.0) celsius.toInt().toString() else celsius.toString()
}

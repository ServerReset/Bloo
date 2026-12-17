package com.bloo.bluelink.data

import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** The EU service's larger operations, as extensions of [EuApi]. */

/** Signs in through the OneApp/CCI flow ([loginCci]). */
suspend fun EuApi.login(username: String, password: String, deviceId: String, pin: String?): EuSession =
    withContext(Dispatchers.IO) {
        loginCci(username, password, deviceId, pin)
    }

// --- Vehicles ------------------------------------------------------------

suspend fun EuApi.vehicles(session: EuSession): List<EuVehicleSummary> = withContext(Dispatchers.IO) {
    val req = Request.Builder().url(spa + "vehicles").get().authHeaders(session, 0).build()
    val list = call(req).path("resMsg", "vehicles") as? JsonArray ?: JsonArray(emptyList())
    list.mapNotNull { entry ->
        val (o, id) = accountCar(entry) ?: return@mapNotNull null
        val type = o["type"]?.str()?.uppercase(Locale.US)
        EuVehicleSummary(
            id = id, name = o["nickname"]?.str() ?: o["vehicleName"]?.str() ?: id.takeLast(6),
            model = o["vehicleName"]?.str() ?: "Car", vin = o["vin"]?.str() ?: id,
            isEv = type == "EV" || type == "PHEV" || type == "PE",
            ccs2 = o["ccuCCS2ProtocolSupport"]?.intLoose() ?: 0, colour = paintOf(o).colour, trim = paintOf(o).trim,
        )
    }
}

/** Maps the CCS2 `state.Vehicle` tree onto [VehicleStatus], using the reference's get_child_value paths (ApiImplType1). */
internal fun EuApi.parseStatus(vh: JsonObject): VehicleStatus {
    val green = vh["Green"] as? JsonObject
    val cabin = vh["Cabin"] as? JsonObject
    val body = vh["Body"] as? JsonObject
    val drivetrain = vh["Drivetrain"] as? JsonObject
    val chassis = vh["Chassis"] as? JsonObject
    val electronics = vh["Electronics"] as? JsonObject

    // Rounded, not truncated: 79.9% read as 79.
    val soc = green.path("BatteryManagement", "BatteryRemain", "Ratio").dbl()?.let { kotlin.math.round(it).toInt() }
    // Not ChargingDoor.State: that is the port door's open flag (ApiImplType1), not cable presence.
    val plug = green.path("ChargingInformation", "ConnectorFastening", "State").intLoose()
        // 0 is "cable out" only on Hyundai; Kia and Genesis also read 0 for a plugged, idle
        // connector, so there it says nothing (ApiImplType1's Hyundai-only branch).
        ?.let { if (it != 0) EvStatus.PLUG_TYPE_UNKNOWN else if (config.fasteningZeroMeansUnplugged) 0 else null }
    val chargeRemain = green.path("ChargingInformation", "Charging", "RemainTime").dbl()
    val rangeKm = (drivetrain.path("FuelSystem", "DTE", "Total")
        ?: drivetrain.path("FuelSystem", "DTE", "EV")).dbl()

    val evStatus = if (green == null) null else EvStatus(
        batteryStatus = soc,
        // True or unknown, never a false inferred from a missing or zero time estimate.
        batteryCharge = if (chargeRemain != null && chargeRemain > 0.0) true else null,
        batteryPlugin = plug,
        drvDistance = rangeKm?.kmToMi()?.let { listOf(DrvDistance(RangeByFuel(Dte(it, 3)))) } ?: emptyList(),
        remainTime2 = chargeRemain?.let { RemainTime2(atc = TimeValue(it, 1)) },
        reservChargeInfos = run {
            val ac = green.path("ChargingInformation", "TargetSoC", "Standard").intLoose()
            val dc = green.path("ChargingInformation", "TargetSoC", "Quick").intLoose()
            if (ac == null && dc == null) null
            else ReservChargeInfos(
                listOfNotNull(
                    dc?.let { TargetSOC(plugType = 0, targetSOClevel = it) },
                    ac?.let { TargetSOC(plugType = 1, targetSOClevel = it) },
                ),
            )
        },
    )

    val door1 = cabin.path("Door", "Row1") as? JsonObject
    val door2 = cabin.path("Door", "Row2") as? JsonObject
    val win1 = cabin.path("Window", "Row1") as? JsonObject
    val win2 = cabin.path("Window", "Row2") as? JsonObject

    // CCS2 per-door "Lock" is inverted (0 = locked); locked only when all present doors report 0.
    val doorLocks = listOfNotNull(
        door1.path("Driver", "Lock").intLoose(),
        door1.path("Passenger", "Lock").intLoose(),
        door2.path("Left", "Lock").intLoose(),
        door2.path("Right", "Lock").intLoose(),
    )

    return VehicleStatus(
        doorLock = if (doorLocks.isEmpty()) null else doorLocks.all { it == 0 },
        engine = vh.path("DrivingReady").flag(),
        trunkOpen = body.path("Trunk", "Open").flag(),
        hoodOpen = body.path("Hood", "Open").flag(),
        defrost = body.path("Windshield", "Front", "Defog", "State").intLoose()?.let { it == 1 },
        doorOpen = if (door1 == null && door2 == null) null else DoorOpen(
            frontLeft = door1.path("Driver", "Open").intLoose(),
            frontRight = door1.path("Passenger", "Open").intLoose(),
            backLeft = door2.path("Left", "Open").intLoose(),
            backRight = door2.path("Right", "Open").intLoose(),
        ),
        windowOpen = if (win1 == null && win2 == null) null else WindowOpen(
            frontLeft = win1.path("Driver", "Open").intLoose(),
            frontRight = win1.path("Passenger", "Open").intLoose(),
            backLeft = win2.path("Left", "Open").intLoose(),
            backRight = win2.path("Right", "Open").intLoose(),
        ),
        dte = rangeKm?.let { Dte(it.kmToMi(), 3) },
        battery = normalizeBattery12V(
            electronics.path("Battery", "Level").intLoose(),
            electronics.path("Battery", "SensorReliability").intLoose(),
        )?.let { Battery12V(batSoc = it) },
        evStatus = evStatus,
        dateTime = vh.path("Date").str(),
        tirePressureLamp = (chassis.path("Axle") as? JsonObject)?.let {
            TirePressureLamp(tirePressureLampAll = chassis.path("Axle", "Tire", "PressureLow").intLoose())
        },
        // The same GSPA cabin tree the doors come from carries the seats and wheel; they were
        // simply never read, so an EU car's comfort state could not show.
        seatHeaterVentState = gspaSeatState(cabin),
        steerWheelHeat = cabin.path("SteeringWheel", "Heat", "State").intLoose(),
        // Climate running: the blower speed is non-zero while it runs (the reference's
        // air_control_is_on for CCS2). Absent on a car that doesn't send it: unknown, not off.
        airCtrlOn = cabin.path("HVAC", "Row1", "Driver", "Blower", "SpeedLevel").intLoose()?.let { it > 0 },
    )
}

/**
 * The seats a GSPA (ccNC) cabin block reports, as the app's 0-8 codes: Row1 Driver/Passenger and
 * Row2 Left/Right, each a climate state. The driver's seat is the car's own driver seat, left or
 * right depending on the market. Null when the car reports none of the four.
 */
internal fun gspaSeatState(cabin: JsonObject?): SeatHeaterVentState? {
    fun seat(row: String, side: String): Int? = cabin.path("Seat", row, side, "Climate", "State").intLoose()
    val fl = seat("Row1", "Driver")
    val fr = seat("Row1", "Passenger")
    val rl = seat("Row2", "Left")
    val rr = seat("Row2", "Right")
    if (fl == null && fr == null && rl == null && rr == null) return null
    return SeatHeaterVentState(fl, fr, rl, rr)
}

suspend fun EuApi.stopClimate(session: EuSession, v: EuVehicleSummary, controlToken: String) =
    control(session, v, controlToken, "temperature", buildJsonObject { put("command", "stop") })

/** Start climate; [ClimateRequest.tempF] is sent as a Celsius half-degree. Body from ApiImplType1's ccs2 start. */
suspend fun EuApi.startClimate(session: EuSession, v: EuVehicleSummary, controlToken: String, req: ClimateRequest) {
    val celsius = Math.round(fToC(req.tempF.toDouble()) * 2) / 2.0
    val driveSide = deviceDriveSide()
    val driverSeat =
        if (driveSide == DriveSide.RIGHT) req.seatFrontRight else req.seatFrontLeft
    val passengerSeat =
        if (driveSide == DriveSide.RIGHT) req.seatFrontLeft else req.seatFrontRight
    val cmd = buildJsonObject {
        put("command", "start")
        put("ignitionDuration", req.durationMinutes)
        put("strgWhlHeating", if (req.steeringWheelHeat.isOn) 1 else 0)
        put("hvacTempType", 1)
        put("hvacTemp", celsius)
        put("sideRearMirrorHeating", 0)
        put("drvSeatLoc", driveSide.ccs2Code)
        put("seatClimateInfo", buildJsonObject {
            // Front pair by ROLE, so it flips with the drive side. The rear pair is named by side
            // in the payload too (rl/rr), so those map straight across and never swap.
            put("drvSeatClimateState", driverSeat.apiValue)
            put("psgSeatClimateState", passengerSeat.apiValue)
            put("rrSeatClimateState", req.seatRearRight.apiValue)
            put("rlSeatClimateState", req.seatRearLeft.apiValue)
        })
        put("tempUnit", "C")
        put("windshieldFrontDefogState", req.defrost)
    }
    // A car without the CCS2 protocol takes the older v1 body (see legacyStartClimate), not this one: the generic
    // control would strip it to a bare {action, deviceId} and every setting here would be lost.
    if (v.ccs2 == 0) legacyStartClimate(session, v, req, celsius) else control(session, v, controlToken, "temperature", cmd)
}

/**
 * Europe's climate temperature steps: 14.0 °C to 31.5 °C in half degrees, which the legacy body
 * carries as a hex index (the reference's temperature_range, `x * 0.5 for x in range(28, 64)`).
 */
internal const val EU_TEMP_MIN_C = 14.0
internal const val EU_TEMP_STEPS = 36

/** The temperature index the legacy Europe climate body carries ("0AH"): the nearest half-degree step. */
internal fun euTempCode(celsius: Double): String {
    val step = Math.round((celsius - EU_TEMP_MIN_C) * 2).toInt().coerceIn(0, EU_TEMP_STEPS - 1)
    return Integer.toHexString(step).padStart(2, '0').uppercase(java.util.Locale.US) + "H"
}

/**
 * The climate start a car without the CCS2 protocol takes, as the reference sends it: the settings live
 * under "options" (seats and wheel included) and the temperature is [euTempCode], not a half-degree.
 */
private suspend fun EuApi.legacyStartClimate(
    session: EuSession, v: EuVehicleSummary, req: ClimateRequest, celsius: Double,
) = withContext(Dispatchers.IO) {
    val body = legacyClimateBody(req, celsius)
    val request = Request.Builder().url(spa + "vehicles/${v.id}/control/temperature")
        .post(body.toString().toRequestBody(jsonMedia))
        .authHeaders(session, v.ccs2).build()
    call(request)
    Unit
}

/** The legacy Europe climate body, as the reference builds it. Pure, pinned by test. */
internal fun legacyClimateBody(req: ClimateRequest, celsius: Double): JsonObject = buildJsonObject {
    put("action", "start")
    put("hvacType", 0)
    put("options", buildJsonObject {
        put("defrost", req.defrost)
        // The bundle selector: 3 is the steering wheel alone (see HEAT_STATUS in the reference).
        put("heating1", if (req.steeringWheelHeat.isOn) 3 else 0)
        put("igniOnDuration", req.durationMinutes)
        put("wheelHeating", req.steeringWheelHeat.apiValue)
        // The car's own 0-8 seat codes, the same ones Canada's command takes.
        put("seatHeaterVentCMD", buildJsonObject {
            put("drvSeatOptCmd", req.seatFrontLeft.apiValue)
            put("astSeatOptCmd", req.seatFrontRight.apiValue)
            put("rlSeatOptCmd", req.seatRearLeft.apiValue)
            put("rrSeatOptCmd", req.seatRearRight.apiValue)
        })
    })
    put("tempCode", euTempCode(celsius))
    put("unit", "C")
}

/** Set AC (plugType 1) and DC (plugType 0) targets via the v1 `.../charge/target` endpoint. */
suspend fun EuApi.setChargeTargets(
    session: EuSession, v: EuVehicleSummary, acPercent: Int, dcPercent: Int,
) = withContext(Dispatchers.IO) {
    val body = buildJsonObject {
        put("targetSOClist", buildJsonArray {
            add(buildJsonObject { put("plugType", 0); put("targetSOClevel", dcPercent) })
            add(buildJsonObject { put("plugType", 1); put("targetSOClevel", acPercent) })
        })
    }.toString().toRequestBody(jsonMedia)
    val req = Request.Builder().url(spa + "vehicles/${v.id}/charge/target")
        .post(body).authHeaders(session, v.ccs2).build()
    call(req)
    Unit
}

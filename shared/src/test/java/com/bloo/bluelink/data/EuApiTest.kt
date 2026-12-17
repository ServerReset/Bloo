package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.Request

/**
 * Pure-JVM coverage for [EuApi.normalizeBattery12V], the 12V-reading filter added
 * after an audit found the CCS2 parse path skipping the sentinel/reliability
 * guard the reference project (`normalize_battery_soc` in
 * hyundai_kia_connect_api's utils.py) applies to the exact same field. Without
 * it, a documented sentinel (255/0xFF, an early ICCU-failure symptom on IONIQ 5 /
 * Kia EV) or an explicit "sensor unreliable" flag would have rendered as a real
 * percentage -- "255% . Good" -- instead of the unknown state the car is
 * actually reporting.
 *
 * Also covers [EuApi.parseStatus]'s plug-detection field, which the same audit
 * found reading the charge-port DOOR's open/closed state instead of whether a
 * cable is actually connected.
 */
class EuApiTest {

    private val api = EuApi(Brand.HYUNDAI_EU)

    // ---- auth header: exactly one Bearer ----

    @Test
    fun `auth headers carry exactly one Bearer and the bare token`() {
        // Regression: the CCI login stored the access token WITH a "Bearer " prefix while authHeaders
        // prepends another, so every authenticated Europe call (the vehicle list first) went out as
        // "Bearer Bearer ..." and the EU API rejected it with a 403.
        val session = EuSession(
            token = "ccs-access-token",
            refresh = null,
            deviceId = "device-1",
            pin = null,
        )
        val header = with(api) { Request.Builder().url("https://example.com/").authHeaders(session, 0) }.build().header("Authorization")
        assertEquals("Bearer ccs-access-token", header)
        // A session saved before the fix carries the prefix too; the header must correct it rather
        // than emit "Bearer Bearer ..." and force a re-login.
        val legacy = session.copy(token = "Bearer ccs-access-token")
        val legacyHeader = with(api) { Request.Builder().url("https://example.com/").authHeaders(legacy, 0) }.build().header("Authorization")
        assertEquals("Bearer ccs-access-token", legacyHeader)
    }

    // ---- plug detection: ConnectorFastening.State, not ChargingDoor.State ----

    /** Minimal CCS2 `Green` tree with just the fields [EuApi.parseStatus] reads
     *  for plug state, so a fixture only has to say what this test cares about. */
    private fun greenFixture(chargingDoorState: Int?, connectorFasteningState: Int?) = buildJsonObject {
        putJsonObject("Green") {
            if (chargingDoorState != null) {
                putJsonObject("ChargingDoor") { put("State", chargingDoorState) }
            }
            putJsonObject("ChargingInformation") {
                if (connectorFasteningState != null) {
                    putJsonObject("ConnectorFastening") { put("State", connectorFasteningState) }
                }
            }
        }
    }

    @Test
    fun `an open charge-port door with nothing plugged in is not read as plugged in`() {
        // The exact real-device shape reported: door open (ChargingDoor.State == 1),
        // no cable connected (ConnectorFastening.State == 0). The old code read
        // ChargingDoor.State directly and would have called this "Plugged in (DC fast)".
        val status = api.parseStatus(greenFixture(chargingDoorState = 1, connectorFasteningState = 0))
        assertEquals(0, status.evStatus?.batteryPlugin)
    }

    @Test
    fun `a closed door over a connected cable is read as plugged in`() {
        // The reverse real shape: door auto-closed over an inserted cable
        // (ChargingDoor.State == 0), connector actually fastened (== 1).
        val status = api.parseStatus(greenFixture(chargingDoorState = 0, connectorFasteningState = 1))
        // Plugged in, kind unknown: the European status does not say AC or DC, so it must not read as DC fast (1).
        assertEquals(EvStatus.PLUG_TYPE_UNKNOWN, status.evStatus?.batteryPlugin)
        assertEquals(true, status.evStatus?.isPluggedIn)
        assertEquals("Plugged in", status.evStatus?.pluggedInLabel)
    }

    @Test
    fun `plug state tracks the connector field regardless of the door field`() {
        for (door in listOf(0, 1, 2)) {
            assertEquals(
                0, api.parseStatus(greenFixture(door, connectorFasteningState = 0)).evStatus?.batteryPlugin,
                "door=$door should not affect an unplugged connector reading",
            )
            assertEquals(
                EvStatus.PLUG_TYPE_UNKNOWN, api.parseStatus(greenFixture(door, connectorFasteningState = 1)).evStatus?.batteryPlugin,
                "door=$door should not affect a plugged connector reading",
            )
        }
    }

    // ---- the GSPA cabin tree: climate, seats and wheel ----

    @Test
    fun `the climate running state comes from the blower level`() {
        fun cabin(blower: Int?) = buildJsonObject {
            putJsonObject("Cabin") {
                putJsonObject("HVAC") {
                    putJsonObject("Row1") {
                        putJsonObject("Driver") {
                            putJsonObject("Blower") { if (blower != null) put("SpeedLevel", blower) }
                        }
                    }
                }
            }
        }
        assertEquals(true, api.parseStatus(cabin(3)).airCtrlOn)
        assertEquals(false, api.parseStatus(cabin(0)).airCtrlOn)
        assertNull(api.parseStatus(cabin(null)).airCtrlOn, "a car that doesn't send it is unknown, not off")
    }

    @Test
    fun `parseStatus carries the cabin tree's seats and wheel`() {
        val vh = buildJsonObject {
            putJsonObject("Cabin") {
                putJsonObject("Seat") {
                    putJsonObject("Row1") {
                        putJsonObject("Driver") { putJsonObject("Climate") { put("State", 8) } }
                        putJsonObject("Passenger") { putJsonObject("Climate") { put("State", 3) } }
                    }
                }
                putJsonObject("SteeringWheel") { putJsonObject("Heat") { put("State", 1) } }
            }
        }
        val status = api.parseStatus(vh)
        assertEquals(SeatHeaterVentState(flSeatHeatState = 8, frSeatHeatState = 3), status.seatHeaterVentState)
        assertEquals(1, status.steerWheelHeat)
    }

    // ---- the legacy (non-CCS2) climate temperature index ----

    @Test
    fun `the legacy climate body carries every setting under options`() {
        val req = ClimateRequest(
            tempF = 72, defrost = true, durationMinutes = 15, steeringWheelHeat = WheelHeatLevel.HIGH,
            seatFrontLeft = SeatLevel.HIGH_HEAT, seatFrontRight = SeatLevel.LOW_COOL,
            seatRearLeft = SeatLevel.MED_HEAT, seatRearRight = SeatLevel.OFF,
        )
        assertEquals(
            """{"action":"start","hvacType":0,"options":{"defrost":true,"heating1":3,"igniOnDuration":15,""" +
                """"wheelHeating":2,"seatHeaterVentCMD":{"drvSeatOptCmd":8,"astSeatOptCmd":3,"rlSeatOptCmd":7,"rrSeatOptCmd":0}},""" +
                """"tempCode":"10H","unit":"C"}""",
            legacyClimateBody(req, 22.0).toString(),
        )
    }

    @Test
    fun `the legacy climate body leaves the wheel bundle off when the wheel is off`() {
        val body = legacyClimateBody(ClimateRequest(tempF = 70, defrost = false, durationMinutes = 5), 21.0)
        assertEquals("""{"defrost":false,"heating1":0,"igniOnDuration":5,"wheelHeating":0,"seatHeaterVentCMD":{"drvSeatOptCmd":0,"astSeatOptCmd":0,"rlSeatOptCmd":0,"rrSeatOptCmd":0}}""", body["options"].toString())
        assertEquals("\"0EH\"", body["tempCode"].toString())
    }

    @Test
    fun `the legacy temperature code is the half-degree index in hex`() {
        assertEquals("00H", euTempCode(14.0), "the lowest step")
        assertEquals("10H", euTempCode(22.0), "16 steps up from 14.0")
        assertEquals("23H", euTempCode(31.5), "the highest step")
        assertEquals("11H", euTempCode(22.3), "snaps to the nearest half degree (22.5)")
        assertEquals("00H", euTempCode(0.0), "below the range clamps")
        assertEquals("23H", euTempCode(40.0), "above the range clamps")
    }

    // ---- normalizeBattery12V ----

    @Test
    fun `an ordinary reading passes through unchanged`() {
        assertEquals(80, api.normalizeBattery12V(level = 80, sensorReliability = 0))
        assertEquals(0, api.normalizeBattery12V(level = 0, sensorReliability = null))
        assertEquals(100, api.normalizeBattery12V(level = 100, sensorReliability = 2))
    }

    @Test
    fun `sensorReliability of exactly 1 means unreliable, regardless of the value`() {
        assertNull(api.normalizeBattery12V(level = 80, sensorReliability = 1))
        // Other reliability codes are not the "unreliable" flag -- only 1 is.
        assertEquals(80, api.normalizeBattery12V(level = 80, sensorReliability = 0))
        assertEquals(80, api.normalizeBattery12V(level = 80, sensorReliability = 2))
    }

    @Test
    fun `out-of-range values are sentinels, not real percentages`() {
        // The documented 0xFF sentinel.
        assertNull(api.normalizeBattery12V(level = 255, sensorReliability = 0))
        assertNull(api.normalizeBattery12V(level = -1, sensorReliability = 0))
        assertNull(api.normalizeBattery12V(level = 101, sensorReliability = 0))
        // The boundaries themselves are valid.
        assertEquals(0, api.normalizeBattery12V(level = 0, sensorReliability = 0))
        assertEquals(100, api.normalizeBattery12V(level = 100, sensorReliability = 0))
    }

    @Test
    fun `a missing level is unknown, not zero`() {
        assertNull(api.normalizeBattery12V(level = null, sensorReliability = 0))
        assertNull(api.normalizeBattery12V(level = null, sensorReliability = null))
    }
}

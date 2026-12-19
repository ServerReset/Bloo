package com.bloo.bluelink.ui

import com.bloo.uicommon.DsLabel

import com.bloo.uicommon.DsSubtle

import com.bloo.uicommon.Pebble

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole


import com.bloo.uicommon.MutedText

import com.bloo.uicommon.StatusRow
import com.bloo.uicommon.StackedRow

import com.bloo.bluelink.data.CarCommandIds
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Speed
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.bloo.bluelink.data.CarLabels
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.coordString
import com.bloo.bluelink.data.degLabel
import com.bloo.bluelink.data.doorLockLabel
import com.bloo.bluelink.data.engineLabel
import com.bloo.bluelink.data.formatDistance
import com.bloo.bluelink.data.openLabels
import com.bloo.bluelink.data.parseOdometerMiles
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.MorphActionButton
import com.bloo.uicommon.PrimaryTextStyle
import com.bloo.uicommon.RevealText
import dev.chrisbanes.haze.HazeState
import androidx.compose.material.icons.filled.Map

/*
 * Search answers with PIECES OF THE APP: the charge bar the hero draws, the lock and horn buttons, the climate switch, the map, the
 * status rows. Each is lifted out of the car's page into a floating glass piece (tagged with where it came from), still live and
 * still doing what it does at home: the lock button locks, the climate button starts the climate.
 */

/** The tag and glyph a topic's piece carries: where in the app it was lifted from. */
private fun FactTopic.origin(strings: com.bloo.bluelink.ui.strings.BlooStrings): Pair<String, ImageVector> = when (this) {
    FactTopic.CHARGE -> strings.diagSectionBatteryRange to AppIcons.BatteryFull
    FactTopic.TWELVE_VOLT -> strings.section12v to AppIcons.BatteryAlert
    FactTopic.DOORS -> strings.doorsAndLock to AppIcons.Lock
    FactTopic.CLIMATE -> strings.pebbleClimate to AppIcons.Climate
    FactTopic.ENGINE -> strings.rowEngine to AppIcons.DirectionsCar
    FactTopic.ODOMETER -> strings.statOdometer to Icons.Filled.Speed
    FactTopic.LOCATION -> strings.pebbleLocation to Icons.Filled.Place
    FactTopic.PEBBLE -> strings.pebbleWord to AppIcons.DirectionsCar
}

/** One lifted piece for [piece], or nothing when the car or its reading has gone. */
@Composable
internal fun SearchPieceView(
    piece: SearchPiece,
    state: UiState,
    vm: AppViewModel,
    appearance: SettingsStore.Appearance,
    hazeState: HazeState?,
) {
    val v = state.vehicles.firstOrNull { it.vin == piece.vin } ?: return
    val statusesNow by vm.statuses.collectAsStateWithLifecycle()
    val status = statusesNow[v.vin] ?: return
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val (origin, icon) = piece.topic.origin(strings)
    LiftedPiece("$origin · ${v.name}", icon, "${piece.vin}:${piece.topic}:${piece.label}", hazeState) {
        when (piece.topic) {
            FactTopic.CHARGE -> ChargePiece(v, status, state, appearance)
            FactTopic.TWELVE_VOLT -> status.battery?.let { b ->
                b.level?.let { StatusRow(strings.section12v, "$it%") }
                b.health?.let { StatusRow(strings.healthRow, it) }
            }
            FactTopic.DOORS -> DoorsPiece(v, status, state, vm)
            FactTopic.CLIMATE -> ClimatePiece(v, status, state, vm, appearance)
            FactTopic.ENGINE -> engineLabel(status.engine)?.let { StatusRow(strings.rowEngine, it) }
            FactTopic.ODOMETER -> parseOdometerMiles(v.odometer)?.let { StatusRow(strings.statOdometer, formatDistance(it, appearance.metricDistance)) }
            FactTopic.LOCATION -> LocationPiece(v, state)
            FactTopic.PEBBLE -> StatusRow(strings.sectionRow, piece.label)
        }
    }
}

/** The hero's own readout, lifted: the big percentage, the segmented charge bar with its limit, and the range and state under it. */
@Composable
private fun ChargePiece(v: Vehicle, status: VehicleStatus, state: UiState, appearance: SettingsStore.Appearance) {
    val readout = chargeReadoutOf(status, state.hasBattery(v), state.hasFuel(v), null, appearance.metricDistance)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        DsText(readout.pctText, role = DsTextRole.Display, weight = FontWeight.Bold)
        Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
            readout.rangeText?.let { com.bloo.uicommon.DsLabel(it) }
            DsSubtle(readout.statusLine)
        }
    }
    ChargeSegmentBar(
        frac = { readout.frac },
        limitPct = readout.limitPct,
        stuckAtLimit = readout.stuckAtLimit,
        charging = readout.charging,
        plugged = readout.plugged,
        modifier = Modifier.fillMaxWidth().height(ChargeBarHeight),
        collapsed = true,
    )
}

/** The lock and horn/lights buttons the car's page has, working from here, and what is open. */
@Composable
private fun DoorsPiece(v: Vehicle, status: VehicleStatus, state: UiState, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    PrimaryActions(v, state, vm)
    // The shared position tokens ("front-left") are canonical data; mapped here so the words read naturally.
    fun posLabel(token: String): String = when (token) {
        "front-left" -> strings.posFrontLeft
        "front-right" -> strings.posFrontRight
        "rear-left" -> strings.posRearLeft
        "rear-right" -> strings.posRearRight
        else -> token
    }
    val open = buildList {
        status.doorOpen?.openLabels()?.forEach { add(strings.doorTpl.replace("%1\$s", posLabel(it))) }
        status.windowOpen?.openLabels()?.forEach { add(strings.windowTpl.replace("%1\$s", posLabel(it))) }
        if (status.trunkOpen == true) add(strings.trunkWord)
        if (status.hoodOpen == true) add(strings.hoodWord)
    }
    if (status.doorOpen != null || status.windowOpen != null) StatusRow(strings.open, if (open.isEmpty()) strings.allClosed else open.joinToString(", "))
    (when (status.doorLock) { true -> strings.locked; false -> strings.unlocked; null -> null })?.let { StatusRow(strings.statDoors, it) }
}

/** The climate state and the one control that matters: stop it while it runs, start it smart when it does not. */
@Composable
private fun ClimatePiece(v: Vehicle, status: VehicleStatus, state: UiState, vm: AppViewModel, appearance: SettingsStore.Appearance) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val on = status.airCtrlOn == true
    val setpoint = status.airTemp?.value?.let { degLabel(it, appearance.useFahrenheit, status.airTemp?.unit) }
    StatusRow(strings.pebbleClimate, if (on) strings.on else strings.off)
    setpoint?.let { StatusRow(strings.setTo, it) }
    val pendingNow by vm.pending.collectAsStateWithLifecycle()
    val pending = pendingNow.isPending(v.vin, "climate")
    if (on) {
        MorphActionButton(strings.stopClimate, AppIcons.Climate, { vm.stopClimate(v) }, Modifier.fillMaxWidth(), pending = pending)
    } else {
        MorphActionButton(strings.smartClimate, AppIcons.SmartClimate, { vm.startSmartClimate(v) }, Modifier.fillMaxWidth(), pending = pending)
    }
}

/** The map the Location pebble draws, and where it is as words. */
@Composable
private fun LocationPiece(v: Vehicle, state: UiState) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val loc = state.locations[v.vin]
    if (loc != null) {
        // The map is the app's one map: this opens it on the car, rather than drawing another.
        val central = LocalCentralMap.current
        MorphActionButton(strings.showOnMap, Icons.Filled.Map, { central?.open(v.vin) }, Modifier.fillMaxWidth())
    }
    (state.placeNames[v.vin] ?: loc?.coordString(4))?.let { StackedRow(strings.rowParkedAt, it) }
}

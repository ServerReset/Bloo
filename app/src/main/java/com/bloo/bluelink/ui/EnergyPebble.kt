package com.bloo.bluelink.ui

import com.bloo.bluelink.data.batteryOf
import com.bloo.bluelink.data.fuelOf

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.PebbleHeaderAction

import com.bloo.uicommon.PebbleStatusGate

import com.bloo.uicommon.PopVisible

import com.bloo.bluelink.design.DsPebble

import com.bloo.uicommon.StatusRow

import com.bloo.uicommon.LocalForceExpanded


/** Charge/fuel pebbles: ChargePebble, FuelPebble, fmtMinutes, degLabel. */

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Power
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import com.bloo.bluelink.data.DEFAULT_AC_CHARGE_LIMIT_PCT
import com.bloo.bluelink.data.DEFAULT_DC_CHARGE_LIMIT_PCT
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.plugKind
import com.bloo.bluelink.data.formatDistance
import com.bloo.bluelink.data.isPluggedOrCharging
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.denyTone
import com.bloo.uicommon.container
import com.bloo.uicommon.content

/** Charge pebble: collapsed shows the charge start/stop control; expand to set the charge limits. */
@Composable
internal fun ChargePebble(v: Vehicle, status: VehicleStatus?, enabled: Boolean, state: UiState, vm: AppViewModel, modifier: Modifier) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    // From the powertrain flow: the pebble's slice key no longer watches it.
    val powerNow by vm.powertrains.collectAsStateWithLifecycle()
    val ev = status?.evStatus
    val charging = ev?.batteryCharge == true
    val plugged = ev.isPluggedOrCharging
    val pendingNow by vm.pending.collectAsStateWithLifecycle()
    val pending = pendingNow.isPending(v.vin, "charge")
    val limitPending = pendingNow.isPending(v.vin, "chargeLimit")
    // The car rejects charge commands while it is running, so every charge control greys out.
    val running = state.isRunning(v)
    // Localized at this layer; the shared CHARGING_WORD also serves widget/watch in canonical English.
    val summary = when {
        charging -> strings.charging
        plugged -> strings.pluggedIdle
        else -> strings.notPlugged
    }

    // AC (level-2) and DC (fast) targets, seeded from the defaults until the car's load. "Set" sends both as a pair.
    var acLimit by remember(v.vin) { mutableIntStateOf(DEFAULT_AC_CHARGE_LIMIT_PCT) }
    var dcLimit by remember(v.vin) { mutableIntStateOf(DEFAULT_DC_CHARGE_LIMIT_PCT) }
    // One latch each, so a car reporting AC before DC still picks up DC. Canada never reports reservChargeInfos, so its
    // pills are hidden (see Brand.capabilities.chargeLimits).
    var acSeeded by remember(v.vin) { mutableStateOf(false) }
    var dcSeeded by remember(v.vin) { mutableStateOf(false) }
    // Not keyed on the VIN alone: that runs once at first composition, usually before the status arrives.
    val acReported = ev?.reservChargeInfos?.level(1)
    val dcReported = ev?.reservChargeInfos?.level(0)
    LaunchedEffect(v.vin, acReported, dcReported) {
        if (!acSeeded) acReported?.let { acLimit = it; acSeeded = true }
        if (!dcSeeded) dcReported?.let { dcLimit = it; dcSeeded = true }
    }
    // Collapsing discards dragged-but-unapplied limits, so reopening shows the car's real targets (the latches seed once).
    val expanded = LocalForceExpanded.current || state.isPebbleExpanded(v.vin, "charge")
    LaunchedEffect(expanded) {
        if (!expanded) {
            acReported?.let { acLimit = it }
            dcReported?.let { dcLimit = it }
        }
    }

    DsPebble(
        v, "charge", com.bloo.bluelink.ui.strings.LocalBlooStrings.current.pebbleCharge, AppIcons.Bolt, state, onToggle = { vm.togglePebble(v, "charge") }, modifier,
        summary = summary,
        headerAction = PebbleHeaderAction(
            label = if (charging) strings.stop else strings.start,
            icon = AppIcons.Bolt,
            onClick = { if (charging) vm.stopCharge(v) else vm.startCharge(v) },
            enabled = plugged && !running,
            pending = pending,
            active = charging,
            // Running means the button is Stop: the deny red.
            activeContainer = denyTone().container,
            activeContent = denyTone().content,
        ),
    ) {
        if (running) DsText(strings.unavailableRunning, role = DsTextRole.Muted)
        // Limits are editable via the AC/DC pills; ChargeFuelBar renders only when forced open for a brand that cannot report
        // limits (Canada), which otherwise has nothing to show.
        if (LocalForceExpanded.current && !v.brand.capabilities.chargeLimits) {
            ChargeFuelBar(
                status,
                batteryOf(v, powerNow),
                fuelOf(v, powerNow),
                state.drivingLabel(v),
                metric = LocalAppearance.current.metricDistance,
            )
        }
        // Its own PopVisible: the row comes and goes live as the car is plugged or unplugged.
        PopVisible(visible = plugged) {
            plugKind(ev?.batteryPlugin)?.let { StatusRow(strings.rowCharger, it.short) }
        }
        // Only for brands that report targets: elsewhere the sliders sit on display defaults and "Set" would push a value the
        // user never chose. See Brand.capabilities.chargeLimits.
        if (v.brand.capabilities.chargeLimits) {
            val limits = listOf(strings.acHomeLimit, strings.dcFastLimit)
            ChargeLimitPill(
                label = strings.acHomeLimit,
                group = limits,
                icon = Icons.Filled.Power,
                limit = acLimit,
                pending = limitPending,
                enabled = enabled && !running,
                onValueChange = { acLimit = it },
                onApply = { vm.setChargeLimits(v, acLimit, dcLimit) },
            )
            ChargeLimitPill(
                label = strings.dcFastLimit,
                group = limits,
                icon = AppIcons.Bolt,
                limit = dcLimit,
                pending = limitPending,
                enabled = enabled && !running,
                onValueChange = { dcLimit = it },
                onApply = { vm.setChargeLimits(v, acLimit, dcLimit) },
            )
        }
    }
}

/** The energy pebble for a gas/hybrid car: fuel and range, no charge UI. Uses the "charge" slot so order/collapse carry over. */
@Composable
internal fun FuelPebble(v: Vehicle, status: VehicleStatus?, state: UiState, vm: AppViewModel, modifier: Modifier) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val refreshingVins by vm.refreshingVins.collectAsStateWithLifecycle()
    val refreshing = v.vin in refreshingVins
    val metric = LocalAppearance.current.metricDistance
    val fuelPct = status?.fuelLevel
    val range = status?.dte?.value?.toInt()
    val summary = when {
        fuelPct != null && range != null -> "$fuelPct% · ${formatDistance(range, metric)}"
        fuelPct != null -> "$fuelPct%"
        range != null -> "${formatDistance(range, metric)}"
        else -> "--"
    }
    DsPebble(v, "fuel", com.bloo.bluelink.ui.strings.LocalBlooStrings.current.pebbleFuel, Icons.Filled.LocalGasStation, state, onToggle = { vm.togglePebble(v, "fuel") }, modifier, summary = summary) {
        // The two StatusRows carry the detail; no hero repeating the summary.
        PebbleStatusGate(status, refreshing, loadingText = strings.fetchingLiveStatus, emptyText = strings.noStatusYet) { status ->
            fuelPct?.let { StatusRow(strings.fuelLevel, "$it%") }
            range?.let { StatusRow(strings.rangeDte, formatDistance(it, metric)) }
            if (fuelPct == null && range == null) DsText(strings.noFuelData, role = DsTextRole.Caption)
        }
    }
}

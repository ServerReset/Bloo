package com.bloo.bluelink.ui

import com.bloo.uicommon.PebbleSection
import com.bloo.uicommon.DsCaption

import com.bloo.bluelink.data.batteryOf
import com.bloo.bluelink.data.fuelOf

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.PebbleHeaderAction


import com.bloo.uicommon.PanelTone
import com.bloo.uicommon.Notice


import com.bloo.bluelink.design.DsPebble

import com.bloo.uicommon.StatusRow

/** Diagnostics pebble: DiagRow, DiagnosticsPebble, warn/yesNo/onOff. */

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.TireRepair
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.degLabel
import com.bloo.bluelink.data.fmtMinutes
import com.bloo.bluelink.data.formatDistance
import com.bloo.bluelink.data.openLabels
import com.bloo.bluelink.data.rangeMiFor
import com.bloo.uicommon.AppIcons
import androidx.compose.ui.graphics.vector.ImageVector

// --- Diagnostics ----------------------------------------------------------

internal data class DiagRow(val label: String, val value: String, val indent: Boolean = false, val group: DiagGroup = DiagGroup.Alerts)

@Composable
internal fun DiagnosticsPebble(v: Vehicle, status: VehicleStatus?, state: UiState, vm: AppViewModel, modifier: Modifier) {
    val a = LocalAppearance.current
    val fahrenheit = a.useFahrenheit
    val metric = a.metricDistance
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    // A pure EV still reports fuelLevel=0, so fuel rows show only where there is a tank.
    val powerNow by vm.powertrains.collectAsStateWithLifecycle()
    val hasFuel = fuelOf(v, powerNow)
    // strings joins the keys: a language switch rebuilds the rows in the new language.
    val rows = remember(strings, status, fahrenheit, metric, hasFuel) { buildList {
        status?.tirePressureLamp?.let { tp ->
            // No psi suffix: `TirePressure.all` is populated from the warning lamp (a 0/1 indicator), not a pressure.
            add(DiagRow(strings.tirePressure, if (tp.hasWarning) strings.warning else strings.ok, group = DiagGroup.Tires))
            tp.frontLeft?.let { add(DiagRow(strings.tireFrontLeft, if (it == 0) strings.ok else strings.warning, indent = true, group = DiagGroup.Tires)) }
            tp.frontRight?.let { add(DiagRow(strings.tireFrontRight, if (it == 0) strings.ok else strings.warning, indent = true, group = DiagGroup.Tires)) }
            tp.rearLeft?.let { add(DiagRow(strings.tireRearLeft, if (it == 0) strings.ok else strings.warning, indent = true, group = DiagGroup.Tires)) }
            tp.rearRight?.let { add(DiagRow(strings.tireRearRight, if (it == 0) strings.ok else strings.warning, indent = true, group = DiagGroup.Tires)) }
        }
        status?.battery?.let { b ->
            b.level?.let { soc ->
                add(DiagRow(strings.section12v, "$soc%", group = DiagGroup.Power))
            }
        }
        status?.evStatus?.batteryStatus?.let { add(DiagRow(strings.driveBattery, "$it%", group = DiagGroup.Power)) }
        status?.rangeMiFor(batteryOf(v, powerNow))?.let { add(DiagRow(strings.statRange, formatDistance(it, metric), group = DiagGroup.Power)) }
        status?.airTemp?.let { t ->
            t.value?.let { add(DiagRow(strings.climateSetpoint, degLabel(it, fahrenheit, t.unit), group = DiagGroup.Comfort)) }
        }
        if (hasFuel) {
            status?.fuelLevel?.let { add(DiagRow(strings.fuelLevel, "$it%", group = DiagGroup.Power)) }
            status?.lowFuelLight?.let { add(DiagRow(strings.lowFuel, if (it) strings.yes else strings.no, group = DiagGroup.Power)) }
        }
        status?.washerFluidStatus?.let { add(DiagRow(strings.washerFluid, if (it) strings.low else strings.ok, group = DiagGroup.Fluids)) }
        status?.breakOilStatus?.let { add(DiagRow(strings.brakeFluid, if (it) strings.check else strings.ok, group = DiagGroup.Fluids)) }
        status?.smartKeyBatteryWarning?.let { add(DiagRow(strings.keyFobBattery, if (it) strings.low else strings.ok, group = DiagGroup.Fluids)) }
        status?.steerWheelHeat?.let { add(DiagRow(strings.rowSteeringWheelHeat, if (it == 0) strings.off else strings.on, group = DiagGroup.Comfort)) }
        status?.sideBackWindowHeat?.let { add(DiagRow(strings.rowRearDefroster, if (it == 0) strings.off else strings.on, group = DiagGroup.Comfort)) }
        status?.sideMirrorHeat?.let { add(DiagRow(strings.rowMirrorHeat, if (it == 0) strings.off else strings.on, group = DiagGroup.Comfort)) }
        status?.seatHeaterVentState?.let { s ->
            val seats = listOfNotNull(
                s.flSeatHeatState?.takeIf { it != 0 }?.let { strings.seatDriver },
                s.frSeatHeatState?.takeIf { it != 0 }?.let { strings.seatPassenger },
                s.rlSeatHeatState?.takeIf { it != 0 }?.let { strings.seatRearLeft },
                s.rrSeatHeatState?.takeIf { it != 0 }?.let { strings.seatRearRight },
            )
            if (seats.isNotEmpty()) add(DiagRow(strings.seatHeatVentActive, seats.joinToString(", "), group = DiagGroup.Comfort))
        }
        status?.evStatus?.batteryPlugin?.let { plugLabel(it, strings) }?.let { add(DiagRow(strings.plug, it, group = DiagGroup.Power)) }
        // fmtMinutes, matching the charge pebble's "Time to full" ("1h 35m").
        status?.evStatus?.minutesToFull?.let { add(DiagRow(strings.rowTimeToFull, fmtMinutes(it), group = DiagGroup.Power)) }
        status?.doorOpen?.openLabels()?.takeIf { it.isNotEmpty() }
            ?.let { add(DiagRow(strings.rowDoorsOpen, it.joinToString(", "))) }
        if (status?.trunkOpen == true) add(DiagRow(strings.rowTrunk, strings.open))
        if (status?.hoodOpen == true) add(DiagRow(strings.rowHood, strings.open))
        if (status?.doorLock == false && status.engine != true) add(DiagRow(strings.lockRow, strings.carUnlockedParked))
    } }
    // The count of actual problems.
    val issueCount = remember(status) {
        listOf(
            status?.tirePressureLamp?.hasWarning == true,
            status?.lowFuelLight == true,
            status?.washerFluidStatus == true,
            status?.breakOilStatus == true,
            status?.smartKeyBatteryWarning == true,
        ).count { it }
    }
    val hasWarning = issueCount > 0
    // A VERDICT, not a tally.
    val diagSummary = remember(rows, hasWarning, issueCount) {
        when {
            rows.isEmpty() -> strings.noData
            !hasWarning -> strings.allSystemsOk
            issueCount == 1 -> strings.oneIssue
            else -> strings.issuesTpl.replace("%1\$s", issueCount.toString())
        }
    }
    DsPebble(
        v, "diagnostics", com.bloo.bluelink.ui.strings.LocalBlooStrings.current.pebbleDiagnostics, Icons.Filled.ErrorOutline, state, onToggle = { vm.togglePebble(v, "diagnostics") }, modifier,
        summary = diagSummary,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        headerAction = if (hasWarning) PebbleHeaderAction(
            label = "",
            icon = AppIcons.Warning,
            onClick = { vm.togglePebble(v, "diagnostics") },
            isWarning = true,
            contentDescription = strings.diagWarningTitle,
        ) else null,
    ) {
        // See diagSummary above.
        if (rows.isEmpty()) DsCaption(strings.noDiagnosticsYet)
        // The problems, named, first; then the readings people check most, large; then everything, grouped.
        val problems = remember(strings, status) {
            listOfNotNull(
                strings.issueTirePressure.takeIf { status?.tirePressureLamp?.hasWarning == true },
                strings.issueLowFuel.takeIf { status?.lowFuelLight == true && hasFuel },
                strings.issueWasherLow.takeIf { status?.washerFluidStatus == true },
                strings.issueBrakeFluid.takeIf { status?.breakOilStatus == true },
                strings.issueKeyFobLow.takeIf { status?.smartKeyBatteryWarning == true },
            )
        }
        if (problems.isNotEmpty()) Notice(problems.joinToString(" · ").replaceFirstChar { it.uppercase() }, PanelTone.Alert, icon = AppIcons.Warning)
        com.bloo.uicommon.StatTiles(
            listOfNotNull(
                status?.tirePressureLamp?.let { com.bloo.uicommon.StatTile(strings.diagSectionTires, if (it.hasWarning) strings.check else strings.ok, alert = it.hasWarning) },
                status?.battery?.level?.let { com.bloo.uicommon.StatTile(strings.section12v, "$it%", alert = it < 50) },
                status?.smartKeyBatteryWarning?.let { com.bloo.uicommon.StatTile(strings.keyFob, if (it) strings.low else strings.ok, alert = it) },
            ),
        )
        // Grouped by what the reading is about, in the order a person would check them; a group with nothing to say is left out.
        val grouped = remember(rows) { rows.groupBy { it.group } }
        DiagGroup.entries.forEach { group ->
            val inGroup = grouped[group].orEmpty()
            if (inGroup.isEmpty()) return@forEach
            val groupTitle = when (group) {
                DiagGroup.Alerts -> strings.diagSectionDoorsAlerts
                DiagGroup.Tires -> strings.diagSectionTires
                DiagGroup.Fluids -> strings.diagSectionFluidsKey
                DiagGroup.Power -> strings.diagSectionBatteryRange
                DiagGroup.Comfort -> strings.diagSectionClimateComfort
            }
            if (group == DiagGroup.Tires) {
                val verdict = inGroup.firstOrNull { !it.indent }
                PebbleSection(
                    groupTitle, group.icon,
                    trailing = verdict?.value,
                    trailingColor = if (verdict?.value == strings.ok) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                ) { com.bloo.uicommon.StatTiles(inGroup.filter { it.indent }.map { com.bloo.uicommon.StatTile(it.label, it.value, alert = it.value != strings.ok) }) }
            } else {
                PebbleSection(groupTitle, group.icon) { inGroup.forEach { StatusRow(it.label, it.value) } }
            }
        }
        // The core figures from the car's full report (tire pressures, battery health, charging power, outside temperature, next
        // service), large and always shown; the rest of what it sends is detail nobody reads at a glance, so it is left out.
        val core = remember(status?.reported) { com.bloo.bluelink.data.CoreFacts.pick(status?.reported.orEmpty()) }
        if (core.isNotEmpty()) {
            PebbleSection(strings.fromTheCar, Icons.Filled.ErrorOutline) {
                com.bloo.uicommon.StatTiles(core.map { com.bloo.uicommon.StatTile(it.label, it.value) })
            }
        }
    }
}

/** The headings of the Diagnostics pebble, in the order they appear. */
internal enum class DiagGroup(val icon: ImageVector) {
    // Problems first, comfort (nice to know) last. Titles are localized at the display site (enum cannot compose).
    Alerts(Icons.Filled.Warning),
    Tires(Icons.Filled.TireRepair),
    Fluids(Icons.Filled.WaterDrop),
    Power(Icons.Filled.BatteryChargingFull),
    Comfort(AppIcons.Climate),
}


/** [com.bloo.bluelink.data.EvStatus.pluggedInLabel] in the app's language. */
private fun plugLabel(plugin: Int, strings: com.bloo.bluelink.ui.strings.BlooStrings): String? = when (plugin) {
    0 -> strings.notPlugged
    com.bloo.bluelink.data.EvStatus.PLUG_TYPE_UNKNOWN -> strings.pluggedInWord
    else -> com.bloo.bluelink.data.plugKind(plugin)?.let { "${strings.pluggedInWord} (${it.short})" }
}

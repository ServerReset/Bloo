package com.bloo.bluelink.ui

import com.bloo.uicommon.PebbleSection
import com.bloo.uicommon.DsCaption

import com.bloo.bluelink.data.batteryOf
import com.bloo.bluelink.data.fuelOf

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.PebbleHeaderAction

import com.bloo.uicommon.BodySmallText

import com.bloo.uicommon.PanelTone
import com.bloo.uicommon.Notice


import com.bloo.bluelink.design.DsPebble

import com.bloo.uicommon.StatusRow

/** Diagnostics pebble: DiagRow, DiagnosticsPebble, warn/yesNo/onOff. */

import com.bloo.uicommon.GapRow
import androidx.compose.runtime.mutableStateOf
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
import com.bloo.bluelink.data.Powertrain
import androidx.compose.ui.graphics.vector.ImageVector

// --- Diagnostics ----------------------------------------------------------

internal data class DiagRow(val label: String, val value: String, val indent: Boolean = false)

@Composable
internal fun DiagnosticsPebble(v: Vehicle, status: VehicleStatus?, state: UiState, vm: AppViewModel, modifier: Modifier) {
    val a = LocalAppearance.current
    val fahrenheit = a.useFahrenheit
    val metric = a.metricDistance
    // A pure EV still reports fuelLevel=0, so fuel rows show only where there is a tank.
    val powerNow by vm.powertrains.collectAsStateWithLifecycle()
    val hasFuel = fuelOf(v, powerNow)
    val rows = remember(status, fahrenheit, metric, hasFuel) { buildList {
        status?.tirePressureLamp?.let { tp ->
            // No psi suffix: `TirePressure.all` is populated from the warning lamp (a 0/1 indicator), not a pressure.
            add(DiagRow("Tire pressure", if (tp.hasWarning) "Warning" else "OK"))
            tp.frontLeft?.let { add(DiagRow("Front left", warn(it), indent = true)) }
            tp.frontRight?.let { add(DiagRow("Front right", warn(it), indent = true)) }
            tp.rearLeft?.let { add(DiagRow("Rear left", warn(it), indent = true)) }
            tp.rearRight?.let { add(DiagRow("Rear right", warn(it), indent = true)) }
        }
        status?.battery?.let { b ->
            b.level?.let { soc ->
                add(DiagRow("12V battery", "$soc%"))
            }
        }
        status?.evStatus?.batteryStatus?.let { add(DiagRow("Drive battery", "$it%")) }
        status?.rangeMiFor(batteryOf(v, powerNow))?.let { add(DiagRow("Range", formatDistance(it, metric))) }
        status?.airTemp?.let { t ->
            t.value?.let { add(DiagRow("Climate setpoint", degLabel(it, fahrenheit, t.unit))) }
        }
        if (hasFuel) {
            status?.fuelLevel?.let { add(DiagRow("Fuel level", "$it%")) }
            status?.lowFuelLight?.let { add(DiagRow("Low fuel", yesNo(it))) }
        }
        status?.washerFluidStatus?.let { add(DiagRow("Washer fluid", if (it) "Low" else "OK")) }
        status?.breakOilStatus?.let { add(DiagRow("Brake fluid", if (it) "Check" else "OK")) }
        status?.smartKeyBatteryWarning?.let { add(DiagRow("Key fob battery", if (it) "Low" else "OK")) }
        status?.steerWheelHeat?.let { add(DiagRow("Steering wheel heat", onOff(it))) }
        status?.sideBackWindowHeat?.let { add(DiagRow("Rear defroster", onOff(it))) }
        status?.sideMirrorHeat?.let { add(DiagRow("Mirror heat", onOff(it))) }
        status?.seatHeaterVentState?.let { s ->
            val seats = listOfNotNull(
                s.flSeatHeatState?.takeIf { it != 0 }?.let { "Driver" },
                s.frSeatHeatState?.takeIf { it != 0 }?.let { "Passenger" },
                s.rlSeatHeatState?.takeIf { it != 0 }?.let { "Rear-left" },
                s.rrSeatHeatState?.takeIf { it != 0 }?.let { "Rear-right" },
            )
            if (seats.isNotEmpty()) add(DiagRow("Seat heat/vent active", seats.joinToString(", ")))
        }
        status?.evStatus?.pluggedInLabel?.let { add(DiagRow("Plug", it)) }
        // fmtMinutes, matching the charge pebble's "Time to full" ("1h 35m").
        status?.evStatus?.minutesToFull?.let { add(DiagRow("Time to full", fmtMinutes(it))) }
        status?.doorOpen?.openLabels()?.takeIf { it.isNotEmpty() }
            ?.let { add(DiagRow("Doors open", it.joinToString(", "))) }
        if (status?.trunkOpen == true) add(DiagRow("Trunk", "Open"))
        if (status?.hoodOpen == true) add(DiagRow("Hood", "Open"))
        if (status?.doorLock == false && status.engine != true) add(DiagRow("Lock", "Car is unlocked while parked"))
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
            rows.isEmpty() -> "No data"
            !hasWarning -> "All systems OK"
            issueCount == 1 -> "1 issue"
            else -> "$issueCount issues"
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
            contentDescription = "Diagnostics warning",
        ) else null,
    ) {
        // See diagSummary above.
        if (rows.isEmpty()) DsCaption("No diagnostics yet.")
        // The problems, named, first; then the readings people check most, large; then everything, grouped.
        val problems = remember(status) {
            listOfNotNull(
                "tire pressure warning".takeIf { status?.tirePressureLamp?.hasWarning == true },
                "low fuel".takeIf { status?.lowFuelLight == true && hasFuel },
                "washer fluid low".takeIf { status?.washerFluidStatus == true },
                "check brake fluid".takeIf { status?.breakOilStatus == true },
                "key fob battery low".takeIf { status?.smartKeyBatteryWarning == true },
            )
        }
        if (problems.isNotEmpty()) Notice(problems.joinToString(" · ").replaceFirstChar { it.uppercase() }, PanelTone.Alert, icon = AppIcons.Warning)
        com.bloo.uicommon.StatTiles(
            listOfNotNull(
                status?.tirePressureLamp?.let { com.bloo.uicommon.StatTile("Tires", if (it.hasWarning) "Check" else "OK", alert = it.hasWarning) },
                status?.battery?.level?.let { com.bloo.uicommon.StatTile("12V battery", "$it%", alert = it < 50) },
                status?.smartKeyBatteryWarning?.let { com.bloo.uicommon.StatTile("Key fob", if (it) "Low" else "OK", alert = it) },
            ),
        )
        // Grouped by what the reading is about, in the order a person would check them; a group with nothing to say is left out.
        val grouped = remember(rows) { rows.groupBy { diagGroupOf(it.label) } }
        DiagGroup.entries.forEach { group ->
            val inGroup = grouped[group].orEmpty()
            if (inGroup.isEmpty()) return@forEach
            if (group == DiagGroup.Tires) {
                val verdict = inGroup.firstOrNull { !it.indent }
                PebbleSection(
                    group.title, group.icon,
                    trailing = verdict?.value,
                    trailingColor = if (verdict?.value == "OK") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                ) { WheelGrid(inGroup.filter { it.indent }) }
            } else {
                PebbleSection(group.title, group.icon) { inGroup.forEach { StatusRow(it.label, it.value) } }
            }
        }
        // The core figures from the car's full report (tire pressures, battery health, charging power, outside temperature, next
        // service), large and always shown; the rest of what it sends is detail nobody reads at a glance, so it is left out.
        val core = remember(status?.reported) { com.bloo.bluelink.data.CoreFacts.pick(status?.reported.orEmpty()) }
        if (core.isNotEmpty()) {
            PebbleSection("From the car", Icons.Filled.ErrorOutline) {
                com.bloo.uicommon.StatTiles(core.map { com.bloo.uicommon.StatTile(it.label, it.value) })
            }
        }
    }
}

/** The headings of the Diagnostics pebble, in the order they appear. */
internal enum class DiagGroup(val title: String, val icon: ImageVector) {
    // Problems first, comfort (nice to know) last.
    Alerts("Doors & alerts", Icons.Filled.Warning),
    Tires("Tires", Icons.Filled.TireRepair),
    Fluids("Fluids & key", Icons.Filled.WaterDrop),
    Power("Battery & range", Icons.Filled.BatteryChargingFull),
    Comfort("Climate & comfort", AppIcons.Climate),
}

/** Which heading a diagnostic reading sits under, by its label. */
internal fun diagGroupOf(label: String): DiagGroup = when (label) {
    "Tire pressure", "Front left", "Front right", "Rear left", "Rear right" -> DiagGroup.Tires
    "12V battery", "Drive battery", "Range", "Fuel level", "Low fuel", "Plug", "Time to full" -> DiagGroup.Power
    "Washer fluid", "Brake fluid", "Key fob battery" -> DiagGroup.Fluids
    "Climate setpoint", "Steering wheel heat", "Rear defroster", "Mirror heat", "Seat heat/vent active" -> DiagGroup.Comfort
    else -> DiagGroup.Alerts
}

internal fun warn(v: Int) = if (v == 0) "OK" else "Warning"
internal fun yesNo(v: Boolean) = if (v) "Yes" else "No"
internal fun onOff(v: Int) = if (v == 0) "Off" else "On"

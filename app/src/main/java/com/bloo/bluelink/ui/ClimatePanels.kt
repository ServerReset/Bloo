package com.bloo.bluelink.ui

import com.bloo.uicommon.ConfirmCancelButtons
import com.bloo.uicommon.DsLabel

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.RollingNumber

import com.bloo.uicommon.innerGlassPanel

import com.bloo.uicommon.PanelShape

import com.bloo.uicommon.LabeledField

import com.bloo.uicommon.ExpandVisibility

import com.bloo.uicommon.StatusRow
import com.bloo.uicommon.SectionLabel


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.AnimatedValue
import com.bloo.uicommon.AnimatedSlider
import com.bloo.bluelink.data.FEEL_STEP_F
import com.bloo.bluelink.data.SeatConfig
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.LocalReduceMotion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import com.bloo.bluelink.data.CLIMATE_TEMP_RANGE_F
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.SeatLevel
import com.bloo.bluelink.data.TempValue
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.WheelHeatLevel
import com.bloo.bluelink.data.cToF
import com.bloo.bluelink.data.degLabel
import com.bloo.bluelink.data.SmartClimatePlan
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.MorphActionButton
import com.bloo.bluelink.data.ClimatePreset
import com.bloo.bluelink.data.SeatHeaterVentState
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.content
import com.bloo.uicommon.tempColor
import com.bloo.bluelink.data.SmartComfort

/** A smart start's request: [base] at [target], with the weather's seat/wheel/defrost [comfort] when known, else [base]'s and no defrost. */
internal fun smartStartRequest(base: ClimateRequest, target: Int, comfort: SmartComfort?): ClimateRequest = base.copy(
    tempF = target,
    defrost = comfort?.defrost ?: false,
    steeringWheelHeat = comfort?.wheel ?: base.steeringWheelHeat,
    seatFrontLeft = comfort?.seatDriver ?: base.seatFrontLeft,
    seatFrontRight = comfort?.seatPassenger ?: base.seatFrontRight,
    seatRearLeft = comfort?.seatRearLeft ?: base.seatRearLeft,
    seatRearRight = comfort?.seatRearRight ?: base.seatRearRight,
)

/** The presets (once there is one) and the controls, each in its own inner panel. */
@Composable
internal fun ClimatePanels(
    presets: List<ClimatePreset>,
    activePresetId: String?,
    fahrenheit: Boolean,
    form: ClimateFormState,
    seats: SeatConfig,
    showSeats: Boolean,
    steeringLevels: List<WheelHeatLevel>,
    onStartPreset: (ClimatePreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onReorderPresets: (List<ClimatePreset>) -> Unit,
    onUpdatePreset: (id: String, name: String, request: ClimateRequest) -> Unit,
    onSaveAsPreset: () -> Unit,
    onAddSeatCooling: () -> Unit,
    /** What the car itself reports for its seats, when it reports anything. */
    reportedSeats: SeatHeaterVentState? = null,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapGroup)) {
        // Only once a preset exists (none made an empty pill); it folds away with the list so deleting the last animates out.
        ExpandVisibility(presets.isNotEmpty()) {
            ClimateSubPanel {
                ClimatePresetSection(
                    presets = presets,
                    activeId = activePresetId,
                    fahrenheit = fahrenheit,
                    onStart = onStartPreset,
                    onDelete = onDeletePreset,
                    onReorder = onReorderPresets,
                    onUpdate = onUpdatePreset,
                    steeringLevels = steeringLevels,
                    seats = seats,
                    showSeats = showSeats,
                )
            }
        }
        // No heading: repeating "Climate" would add a word and no meaning.
        ClimateSubPanel {
            ClimateControlsSection(
                form = form,
                fahrenheit = fahrenheit,
                seats = seats,
                // The caller passes state.powertrainOf, not the raw v.isEv: a user's powertrain override is honoured here too.
                showSeats = showSeats,
                onSaveAsPreset = onSaveAsPreset,
                steeringLevels = steeringLevels,
                onAddSeatCooling = onAddSeatCooling,
                reportedSeats = reportedSeats,
            )
        }
    }
}

/** The climate card while the car runs and refuses remote commands: what it reports if climate is on, else why it cannot start. */
@Composable
internal fun ClimateWhileRunning(status: VehicleStatus?, fahrenheit: Boolean) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    if (status == null) {
        DsText(strings.climateCantStartRunning, role = DsTextRole.Muted)
        return
    }
    DsText(strings.climateOnAtCarReadOnly, role = DsTextRole.Muted)
    status.airTemp?.let { t ->
        t.value?.let { StatusRow(strings.setTo, degLabel(it, fahrenheit, t.unit)) }
    }
    status.defrost?.let { StatusRow(strings.rowDefrost, if (it) strings.on else strings.off) }
    status.steerWheelHeat?.let { StatusRow(strings.rowSteeringWheelHeat, if (it == 0) strings.off else strings.on) }
    status.seatHeaterVentState?.let { s ->
        listOf(
            strings.driverSeat to s.flSeatHeatState,
            strings.passengerSeat to s.frSeatHeatState,
            strings.rearLeftSeat to s.rlSeatHeatState,
            strings.rearRightSeat to s.rrSeatHeatState,
        ).forEach { (label, level) ->
            if (level != null) StatusRow(label, seatLevelText(SeatLevel.fromApi(level), strings))
        }
    }
}

/**
 * Smart climate as one card: target and outside temperature, an influence slider leaning hot or cold, a start button,
 * and the factors that moved the target. With no weather yet, the button fetches it on press.
 */
@Composable
internal fun SmartClimateSection(
    ambientF: Int?,
    plan: SmartClimatePlan?,
    fahrenheit: Boolean,
    enabled: Boolean,
    /** The influence slider's answer, in degrees from the plan (negative colder, positive hotter), submitted with the start. */
    onSubmitFeel: (Int) -> Unit,
    onStartUnread: () -> Unit,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        // The label and the outside temperature share one line; the target is the card's one big number.
        com.bloo.uicommon.FitOrStack(
            startMin = null,
            modifier = Modifier.fillMaxWidth(),
            gap = GapRow,
            // The button under it says "smart climate" itself; at very large text the heading is only a repeat.
            start = { if (!com.bloo.uicommon.roomForTextIsNarrow()) SectionLabel(strings.smartClimate) },
            end = { if (ambientF != null) DsText(strings.outsideTpl.replace("%1\$s", degLabel(ambientF.toString(), fahrenheit)), role = DsTextRole.Muted) },
        )
        if (plan == null || ambientF == null) {
            // Not the section's name again (the heading says it). The button reads the weather and starts.
            MorphActionButton(label = strings.startSmartClimate, icon = Icons.Filled.AcUnit, onClick = onStartUnread, enabled = enabled)
            return@Column
        }
        // Influence: lean the target colder or hotter than the plan. It opens in the middle, on the plan as it stands.
        var influence by remember(plan.targetF) { mutableFloatStateOf(0f) }
        val step = influence.roundToInt().coerceIn(-1, 1)
        val target = plan.targetF + step * FEEL_STEP_F
        // The card's one big number: the target, following the slider.
        RollingNumber(
            text = degLabel(target.toString(), fahrenheit),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Black,
            // The same warm-to-cool tint as the temperature control below, so both temperatures on the card read alike.
            color = tempColor(target, CLIMATE_TEMP_RANGE_F.first.toFloat(), CLIMATE_TEMP_RANGE_F.last.toFloat()),
        )
        val haptics = LocalHaptics.current
        com.bloo.uicommon.SliderEnds(start = strings.colder, end = strings.hotter)
        AnimatedSlider(
            value = influence,
            onValueChange = { influence = it },
            valueRange = -1f..1f,
            steps = 1,
            onStepTick = { haptics?.tick() },
            onSettle = { haptics?.click() },
            enabled = enabled,
        )
        // The start and the reasons' toggle share one row; the reasons, one per line, fold open below.
        var showWhy by remember { mutableStateOf(false) }
        val reasons = plan.reasons.joinToString("\n").takeIf { it.isNotBlank() }
        com.bloo.uicommon.FitOrStack(
            startMin = null,
            modifier = Modifier.fillMaxWidth(),
            gap = GapRow,
            start = {
                MorphActionButton(
                    label = strings.startAtTpl.replace("%1\$s", degLabel(target.toString(), fahrenheit)),
                    icon = Icons.Filled.AcUnit,
                    onClick = { onSubmitFeel(step * FEEL_STEP_F) },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            end = { if (reasons != null) MorphTextButton(if (showWhy) strings.hideWhy else strings.whyBtn, onClick = { showWhy = !showWhy }) },
        )
        if (reasons != null) ExpandVisibility(showWhy) { DsText(reasons, role = DsTextRole.Muted) }
    }
}

/** Names the climate settings on screen as a new preset, in place under the controls: no pop-up. */
@Composable
internal fun SavePresetForm(onSave: (String) -> Unit, onCancel: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    var name by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        LabeledField(name, { name = it }, strings.nameLabel)
        ConfirmCancelButtons(strings.save, onConfirm = { if (name.isNotBlank()) onSave(name.trim()) }, onCancel = onCancel, enabled = name.isNotBlank(), cancel = strings.cancel)
    }
}

/** One seat as the running summary reads it: its name, the car's raw state, what was sent, and what the hardware offers. */
private data class SeatReading(val label: String, val fromCar: Int?, val sent: SeatLevel?, val heat: Boolean, val cool: Boolean, val rear: Boolean)

/**
 * What a running climate shows instead of its controls: the set temperature, how long it runs and everything that is on, seats
 * included. The car's own reading wins where it gives one; until then (it lags a command, and many cars never report their seats)
 * the settings just [sent] stand in, so the card shows what is running the moment the command goes.
 */
@Composable
internal fun ClimateRunningSummary(status: VehicleStatus?, sent: ClimateRequest?, presetName: String?, fahrenheit: Boolean, seats: SeatConfig) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val setTo = sent?.let { degLabel(it.tempF.toString(), fahrenheit) }
        ?: status?.airTemp?.let { t -> t.value?.let { degLabel(it, fahrenheit, t.unit) } }
    val defrostOn = status?.defrost ?: sent?.defrost
    val wheelOn = status?.steerWheelHeat?.let { it != 0 } ?: sent?.steeringWheelHeat?.isOn
    val seatsFromCar = status?.seatHeaterVentState
    val highlights = buildList {
        presetName?.let { add(strings.presetWord to it) }
        sent?.durationMinutes?.let { add(strings.runsFor to strings.minutesTpl.replace("%1\$s", it.toString())) }
        if (defrostOn == true) add(strings.rowDefrost to strings.on)
        if (wheelOn == true) add(strings.steeringWheel to strings.on)
        // Every seat, always: an off seat reads "Off" rather than dropping out of the list. The car's reading where it sends
        // one; each seat with its own level counts, so a single-level rear seat reads "On" as its slider does.
        listOf(
            SeatReading(strings.seatDriver, seatsFromCar?.flSeatHeatState, sent?.seatFrontLeft, seats.driverHeat, seats.driverCool, rear = false),
            SeatReading(strings.seatPassenger, seatsFromCar?.frSeatHeatState, sent?.seatFrontRight, seats.passHeat, seats.passCool, rear = false),
            SeatReading(strings.rearLeft, seatsFromCar?.rlSeatHeatState, sent?.seatRearLeft, seats.rearLeftHeat, seats.rearLeftCool, rear = true),
            SeatReading(strings.rearRight, seatsFromCar?.rrSeatHeatState, sent?.seatRearRight, seats.rearRightHeat, seats.rearRightCool, rear = true),
        ).forEach { seat ->
            val heat = heatSteps(seat.heat, seat.rear, seat.fromCar)
            val cool = coolSteps(seat.cool, seat.fromCar)
            val shown = seat.fromCar?.let { seatReadout(SeatLevel.fromApi(it), heat, cool, strings) }
                ?: seat.sent?.let { seatReadout(it, heat, cool, strings) }
            if (shown != null) add(seat.label to shown)
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        setTo?.let {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DsText(strings.setTo, role = DsTextRole.Secondary, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                AnimatedValue(
                    it,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    reduceMotion = LocalReduceMotion.current,
                )
            }
        }
        highlights.forEach { (label, value) -> ClimateHighlight(label, value) }
        if (highlights.isEmpty()) DsText(strings.nothingElseOn, role = DsTextRole.Muted)
    }
}

@Composable
private fun ClimateHighlight(label: String, value: String) {
    // The value drops under its label before either is cut.
    com.bloo.uicommon.FitOrStack(
        startMin = null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = GapGroup, vertical = GapRow),
        gap = GapRow,
        start = { com.bloo.uicommon.DsLabel(label, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 2) },
        end = { com.bloo.uicommon.TitleText(value, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 2) },
    )
}

internal fun TempValue.asFahrenheit(): Int? {
    val n = value?.toDoubleOrNull() ?: return null
    return (if (unit == 0) cToF(n) else n).roundToInt()
}

/** One of the climate pebble's inline sub-areas (presets, seats & wheel): the app's inner glass panel, full width. */
@Composable
private fun ClimateSubPanel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().innerGlassPanel(), verticalArrangement = Arrangement.spacedBy(GapRow), content = content)
}

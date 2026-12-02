package com.bloo.bluelink.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.AnimatedValue
import com.bloo.uicommon.AnimatedSlider
import com.bloo.bluelink.data.FEEL_STEP_F
import com.bloo.bluelink.data.smartClimateMode
import com.bloo.bluelink.data.smartComfort
import com.bloo.bluelink.data.SeatConfig
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.LocalReduceMotion
import com.bloo.uicommon.PrimaryTextStyle
import com.bloo.uicommon.SecondaryTextStyle
import com.bloo.uicommon.RevealText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import com.bloo.bluelink.data.CLIMATE_TEMP_RANGE_F
import com.bloo.bluelink.data.CarLabels
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.SeatLevel
import com.bloo.bluelink.data.TempValue
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.WheelHeatLevel
import com.bloo.bluelink.data.ambientFahrenheit
import com.bloo.bluelink.data.cToF
import com.bloo.bluelink.data.climatePresets
import com.bloo.bluelink.data.degLabel
import com.bloo.bluelink.data.deleteClimatePreset
import com.bloo.bluelink.data.saveClimatePreset
import com.bloo.bluelink.data.settingsMode
import com.bloo.bluelink.data.ClimateChoices
import com.bloo.bluelink.data.SmartClimatePlan
import com.bloo.bluelink.data.smartClimatePlan
import androidx.compose.ui.platform.LocalContext
import com.bloo.bluelink.data.smartClimateTargetF
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.snapshotFlow
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.denyTone
import com.bloo.uicommon.MorphActionButton
import com.bloo.uicommon.container
import com.bloo.bluelink.data.ClimatePreset
import com.bloo.bluelink.data.Powertrain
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
            )
        }
    }
}

/** The climate card while the car runs and refuses remote commands: what it reports if climate is on, else why it cannot start. */
@Composable
internal fun ClimateWhileRunning(status: VehicleStatus?, fahrenheit: Boolean) {
    if (status == null) {
        RevealMutedText("Climate can't be started while the car is running.")
        return
    }
    RevealMutedText("On at the car. Read-only while the car is running.")
    status.airTemp?.let { t ->
        t.value?.let { StatusRow("Set to", degLabel(it, fahrenheit, t.unit)) }
    }
    status.defrost?.let { StatusRow("Defrost", if (it) "On" else "Off") }
    status.steerWheelHeat?.let { StatusRow("Steering wheel heat", onOff(it)) }
    status.seatHeaterVentState?.let { s ->
        listOf(
            "Driver seat" to s.flSeatHeatState,
            "Passenger seat" to s.frSeatHeatState,
            "Rear left seat" to s.rlSeatHeatState,
            "Rear right seat" to s.rrSeatHeatState,
        ).forEach { (label, level) ->
            if (level != null) StatusRow(label, seatLevelLabel(level))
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
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        // The label and the outside temperature share one line; the target is the card's one big number.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(CarLabels.SMART_CLIMATE)
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            if (ambientF != null) RevealMutedText("${degLabel(ambientF.toString(), fahrenheit)} outside")
        }
        if (plan == null || ambientF == null) {
            // Not the section's name again (the heading says it). The button reads the weather and starts.
            MorphActionButton(label = "Start smart climate", icon = Icons.Filled.AcUnit, onClick = onStartUnread, enabled = enabled)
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            RevealMutedText("Colder")
            RevealMutedText("Hotter")
        }
        AnimatedSlider(
            value = influence,
            onValueChange = { influence = it },
            valueRange = -1f..1f,
            steps = 1,
            onStepTick = { haptics?.tick() },
            onSettle = { haptics?.click() },
            enabled = enabled,
        )
        MorphActionButton(
            label = "Start at ${degLabel(target.toString(), fahrenheit)}",
            icon = Icons.Filled.AcUnit,
            onClick = { onSubmitFeel(step * FEEL_STEP_F) },
            enabled = enabled,
        )
        // The reasons sit behind a toggle, one per line, for when someone asks why.
        var showWhy by remember { mutableStateOf(false) }
        val reasons = plan.reasons.joinToString("\n").takeIf { it.isNotBlank() }
        if (reasons != null) {
            MorphTextButton(if (showWhy) "Hide why" else "Why this temperature?", onClick = { showWhy = !showWhy })
            if (showWhy) RevealMutedText(reasons)
        }
    }
}

/** Names the climate settings on screen as a new preset, in place under the controls: no pop-up. */
@Composable
internal fun SavePresetForm(onSave: (String) -> Unit, onCancel: () -> Unit) {
    var name by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        LabeledField(name, { name = it }, "Name")
        ConfirmCancelButtons("Save", onConfirm = { if (name.isNotBlank()) onSave(name.trim()) }, onCancel = onCancel, enabled = name.isNotBlank())
    }
}

/** What a running climate shows instead of its controls: the car-reported set temperature and what is on. */
@Composable
internal fun ClimateRunningSummary(status: VehicleStatus?, presetName: String?, fahrenheit: Boolean) {
    val setTo = status?.airTemp?.let { t -> t.value?.let { degLabel(it, fahrenheit, t.unit) } }
    val highlights = buildList {
        presetName?.let { add("Preset" to it) }
        if (status?.defrost == true) add("Defrost" to "On")
        if (status?.steerWheelHeat?.let { it != 0 } == true) add("Steering wheel" to "On")
        status?.seatHeaterVentState?.let { seatState ->
            // Every seat, always: an off seat reads "Off" rather than dropping out of the list.
            listOf(
                "Driver" to seatState.flSeatHeatState,
                "Passenger" to seatState.frSeatHeatState,
                "Rear left" to seatState.rlSeatHeatState,
                "Rear right" to seatState.rrSeatHeatState,
            ).forEach { (label, state) ->
                if (state != null) add(label to seatLevelLabel(state))
            }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        setTo?.let {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RevealText("Set to", style = SecondaryTextStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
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
        if (highlights.isEmpty()) RevealMutedText("Nothing else is on.")
    }
}

/** A seat's heat or vent level as the card shows it: its label, or "Off" for a seat that is off. */
private fun seatLevelLabel(state: Int): String {
    val level = SeatLevel.fromApi(state)
    return if (level == SeatLevel.OFF) "Off" else level.label
}

@Composable
private fun ClimateHighlight(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = GapGroup, vertical = GapRow),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RevealText(
            label, style = PrimaryTextStyle(), fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, modifier = Modifier.weight(1f),
        )
        RevealText(
            value, style = PrimaryTextStyle(), fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1,
        )
    }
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

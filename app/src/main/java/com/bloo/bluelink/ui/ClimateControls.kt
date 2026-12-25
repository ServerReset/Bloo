package com.bloo.bluelink.ui

import com.bloo.uicommon.ConfirmCancelButtons
import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.RollingNumber

import com.bloo.uicommon.ClusterButton
import com.bloo.uicommon.ButtonCluster


import com.bloo.uicommon.StandardShape

import com.bloo.uicommon.LabeledField

import com.bloo.uicommon.mutedContentColor

import com.bloo.uicommon.ExpandVisibility

import com.bloo.uicommon.SectionLabel

import androidx.compose.foundation.border
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import com.bloo.bluelink.data.WheelHeatLevel
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import com.bloo.bluelink.data.CLIMATE_TEMP_RANGE_F
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.bloo.bluelink.data.ClimatePreset
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.data.SeatLevel
import com.bloo.bluelink.data.cToF
import com.bloo.bluelink.data.climatePresetTemp
import com.bloo.bluelink.data.fToC
import com.bloo.uicommon.BlooSlider
import com.bloo.uicommon.ButtonIcon
import com.bloo.uicommon.ReorderableRows
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.MorphIconButton
import com.bloo.uicommon.SecondaryTextStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.bloo.uicommon.ButtonTargetHeight
import com.bloo.uicommon.ButtonIconGap
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.ChipPaddingH
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.content

/** Reusable climate-control pieces (the charge-limit pill is also used by EnergyPebble). */

/** Seat colour by intensity: light-to-dark blue for cool, red for heat, on the [Cool]/[Heat] tokens. */
@Composable
internal fun seatTint(level: SeatLevel): Color = when {
    level.isCool -> androidx.compose.ui.graphics.lerp(
        androidx.compose.ui.graphics.lerp(Color(com.bloo.bluelink.data.BlooColors.cool), MaterialTheme.colorScheme.surface, com.bloo.uicommon.BlooAlpha.ClimateTintBlend),
        Color(com.bloo.bluelink.data.BlooColors.cool),
        ((level.apiValue - 3) / 2f).coerceIn(0f, 1f),
    )
    level.isHeat -> androidx.compose.ui.graphics.lerp(
        androidx.compose.ui.graphics.lerp(Color(com.bloo.bluelink.data.BlooColors.heat), MaterialTheme.colorScheme.surface, com.bloo.uicommon.BlooAlpha.ClimateTintBlend),
        Color(com.bloo.bluelink.data.BlooColors.heat),
        ((level.apiValue - 6) / 2f).coerceIn(0f, 1f),
    )
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

// --- Climate presets section ----------------------------------------------

@Composable
internal fun ClimatePresetSection(
    presets: List<ClimatePreset>,
    activeId: String?,
    fahrenheit: Boolean,
    onStart: (ClimatePreset) -> Unit,
    onDelete: (String) -> Unit,
    onReorder: (List<ClimatePreset>) -> Unit,
    onUpdate: (id: String, name: String, request: ClimateRequest) -> Unit,
    seats: SeatConfig,
    showSeats: Boolean,
    steeringLevels: List<WheelHeatLevel> = WheelHeatLevel.entries,
) {
    // Track IDs mid-exit so the item stays visible until its shrink animation ends.
    var deletingIds by remember { mutableStateOf(setOf<String>()) }
    // The preset being edited: its row turns into the editor in place, until it is saved, deleted or cancelled.
    var editingId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    // Delete with the row's shrink: the id is held mid-exit until the animation ends, then the preset goes.
    val removePreset: (String) -> Unit = { id ->
        scope.launch {
            deletingIds = deletingIds + id
            delay(com.bloo.uicommon.MotionDeleteOut)
            onDelete(id)
            deletingIds = deletingIds - id
        }
    }

    ExpandVisibility(presets.isNotEmpty(), from = Alignment.Bottom) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Inside the visibility gate, so an empty section has no heading and it animates away with the last preset.
            SectionLabel(com.bloo.bluelink.ui.strings.LocalBlooStrings.current.presetsLabel)
            Spacer(Modifier.height(GapHairline))
            // Full-width reorderable rows: drag handle to re-rank, tap to apply.
            ReorderableRows(
                items = presets,
                keyOf = { it.id },
                onReorder = onReorder,
            ) { preset, itemDragHandle, _ ->
                // A row is its pill, or its editor in place (no pop-up). The pill is the drag handle; an open editor is not, so its
                // sliders take the touch. A deleted preset fades out in place and the list closes up.
                val gone = preset.id in deletingIds
                Column(Modifier.fillMaxWidth()) {
                    ExpandVisibility(editingId != preset.id) {
                        PresetPill(
                            name = preset.name,
                            temp = climatePresetTemp(preset.request, fahrenheit),
                            active = preset.id == activeId,
                            onStart = { onStart(preset) },
                            onEdit = { editingId = preset.id },
                            modifier = itemDragHandle.graphicsLayer { alpha = if (gone) 0f else 1f },
                        )
                    }
                    ExpandVisibility(editingId == preset.id) {
                        PresetEditor(
                            preset = preset,
                            fahrenheit = fahrenheit,
                            seats = seats,
                            showSeats = showSeats,
                            steeringLevels = steeringLevels,
                            onSave = { name, request ->
                                onUpdate(preset.id, name, request)
                                editingId = null
                            },
                            onCancel = { editingId = null },
                            onDelete = {
                                editingId = null
                                removePreset(preset.id)
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(GapHairline))
        }
    }
}

/** A preset open for editing in place of its pill: its name, the climate controls (no save of their own), Save/Cancel/Delete. */
@Composable
private fun PresetEditor(
    preset: ClimatePreset,
    fahrenheit: Boolean,
    seats: SeatConfig,
    showSeats: Boolean,
    steeringLevels: List<WheelHeatLevel>,
    onSave: (String, ClimateRequest) -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    var name by remember(preset.id) { mutableStateOf(preset.name) }
    val form = rememberClimateForm(preset.id, preset.request)
    // Its own panel, with an accent edge, so it reads as the one preset being edited and where its controls are.
    val panel = StandardShape
    Column(
        Modifier
            .fillMaxWidth()
            .clip(panel)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(com.bloo.uicommon.BlooSize.HairlineStroke, MaterialTheme.colorScheme.primary.copy(alpha = com.bloo.uicommon.BlooAlpha.SelectedRim), panel)
            // A step tighter than a card: it already sits two panels deep, and a narrow phone needs the width.
            .padding(GapRow),
        verticalArrangement = Arrangement.spacedBy(GapRow),
    ) {
        // Delete sits in the editor's header; opening the editor is the deliberate step, so it does not arm.
        val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
        com.bloo.uicommon.TitleRow(strings.editPreset) {
            MorphIconButton(
                onClick = onDelete,
                description = strings.deleteTpl.replace("%1\$s", preset.name),
                emphasis = ButtonEmphasis.Deny,
            ) {
                ButtonIcon(Icons.Filled.Delete, strings.deleteTpl.replace("%1\$s", preset.name))
            }
        }
        LabeledField(name, { name = it }, strings.nameLabel)
        // What the preset does: the same controls the climate section uses, with its save button left out.
        ClimateControlsSection(
            form = form, fahrenheit = fahrenheit, seats = seats, showSeats = showSeats,
            onSaveAsPreset = null, steeringLevels = steeringLevels,
        )
        ConfirmCancelButtons(
            strings.save,
            onConfirm = { if (name.isNotBlank()) onSave(name.trim(), form.toRequest()) },
            onCancel = onCancel,
            enabled = name.isNotBlank(),
            cancel = strings.cancel,
        )
    }
}

/**
 * One preset as a two-button cluster at lock-button height: the name (ellipsized) and its temperature, filled while
 * running, plus a pencil to edit. The row is the drag handle.
 */
@Composable
internal fun PresetPill(
    name: String,
    temp: String,
    active: Boolean,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHaptics.current
    ButtonCluster(
        listOf(
            ClusterButton(
                onClick = onStart,
                onClickHaptic = { haptics?.click() },
                active = active,
                weight = 1f,
                // No vertical padding of its own: the button's standard height is the whole of it.
                contentPadding = PaddingValues(horizontal = ChipPaddingH),
                content = {
                    ButtonIcon(Icons.Filled.AcUnit)
                    Spacer(Modifier.width(ButtonIconGap))
                    // The temperature drops under the name before a short name would be cut.
                    com.bloo.uicommon.FitOrStack(
                        startMin = com.bloo.uicommon.rememberWordWidth(name, com.bloo.uicommon.ButtonLabelStyle.copy(fontWeight = FontWeight.SemiBold)),
                        modifier = Modifier.weight(1f),
                        gap = GapRow,
                        start = {
                            DsText(
                                name,
                                role = DsTextRole.Button,
                                weight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        end = { DsText(temp, role = DsTextRole.Button, weight = FontWeight.Bold, maxLines = 1) },
                    )
                },
            ),
            ClusterButton(
                onClick = { haptics?.tick(); onEdit() },
                content = { ButtonIcon(Icons.Filled.Edit, com.bloo.bluelink.ui.strings.LocalBlooStrings.current.editTpl.replace("%1\$s", name)) },
            ),
        ),
        // The same standard button height as the lock and unlock buttons beside it, not the height of its own text.
        modifier = modifier.fillMaxWidth().heightIn(min = ButtonTargetHeight),
    )
}

// --- Charge limits --------------------------------------------------------

/** One step of a temperature in the unit the car is shown in, kept inside the car's range and never off a whole degree. */
internal fun stepTempF(tempF: Int, step: Int, fahrenheit: Boolean): Int {
    if (fahrenheit) return (tempF + step).coerceIn(CLIMATE_TEMP_RANGE_F.first, CLIMATE_TEMP_RANGE_F.last)
    val c = fToC(tempF.toDouble()).roundToInt() + step
    return cToF(c.toDouble()).roundToInt().coerceIn(CLIMATE_TEMP_RANGE_F.first, CLIMATE_TEMP_RANGE_F.last)
}

/** A climate setting as a big rolling value above one slider, with −/+ stepping by [nextValue]; for temperature and run time. */
@Composable
internal fun ClimateStepper(
    value: String,
    caption: String,
    big: Boolean,
    current: Int,
    range: IntRange,
    tint: Color,
    onChange: (Int) -> Unit,
    nextValue: (current: Float, direction: Int) -> Float = { c, d -> c + d },
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        RollingNumber(
            text = value,
            style = if (big) MaterialTheme.typography.displaySmall else SecondaryTextStyle(),
            // Heavier than the rest: the values are the point, and Bold read thin on a tinted surface.
            fontWeight = if (big) FontWeight.Black else FontWeight.ExtraBold,
            color = tint,
        )
        DsCaption(caption, color = mutedContentColor())
        Spacer(Modifier.height(GapRow))
        BlooSlider(
            lowerTpl = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.lowerTpl,
            raiseTpl = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.raiseTpl,
            valueWord = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.valueWord,
            value = current.toFloat(),
            valueRange = range.first.toFloat()..range.last.toFloat(),
            // One stop per whole value: the stops in between the two ends.
            steps = range.last - range.first - 1,
            nextValue = nextValue,
            onValueChange = { onChange(it.roundToInt()) },
        )
    }
}

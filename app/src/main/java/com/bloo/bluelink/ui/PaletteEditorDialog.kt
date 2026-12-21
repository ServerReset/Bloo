package com.bloo.bluelink.ui

import com.bloo.uicommon.DsToggle

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton




import com.bloo.uicommon.BlooTextField

import com.bloo.uicommon.ExpandVisibility

import com.bloo.uicommon.ToggleRow

import com.bloo.uicommon.ArmedDeleteButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.onClick
import com.bloo.bluelink.data.SettingsStore
import com.bloo.uicommon.BlooSlider
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphActionButton
import com.bloo.uicommon.GlassAlertDialog
import com.bloo.uicommon.ColorPickerCanvas

/** Dialog to create or edit a [CustomPaletteData]. */
@Composable
internal fun PaletteEditorDialog(
    editing: CustomPaletteData?,
    onSave: (CustomPaletteData) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val paletteId = remember(editing) { editing?.id ?: UUID.randomUUID().toString() }
    var name by remember(editing) { mutableStateOf(editing?.name ?: strings.customPaletteName) }
    var primaryColor by remember(editing) {
        mutableStateOf(editing?.primaryArgb?.let { Color(it.toLong() and 0xFFFFFFFFL) } ?: ColorPalette.BLUE.swatch)
    }
    var useSecondary by remember(editing) { mutableStateOf(editing?.secondaryArgb != null) }
    var secondaryColor by remember(editing) {
        mutableStateOf(editing?.secondaryArgb?.let { Color(it.toLong() and 0xFFFFFFFFL) } ?: ColorPalette.VIOLET.swatch)
    }
    var useTertiary by remember(editing) { mutableStateOf(editing?.tertiaryArgb != null) }
    var tertiaryColor by remember(editing) {
        mutableStateOf(editing?.tertiaryArgb?.let { Color(it.toLong() and 0xFFFFFFFFL) } ?: ColorPalette.TEAL.swatch)
    }
    // No leading icon (title-led); delete rides titleTrailing; the shell scrolls its body, so no inner verticalScroll.
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = if (editing == null) strings.newPaletteTitle else strings.editPaletteTpl.replace("%1\$s", editing.name),
        titleTrailing = if (editing != null) {
            {
                ArmedDeleteButton(deleteLabel = strings.deleteTpl.format(editing.name), confirmDeleteLabel = strings.confirmDeleteTpl.format(editing.name), onConfirm = { onDelete(paletteId); onDismiss() })
            }
        } else null,
        text = {
                BlooTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { DsText(strings.nameLabel) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                ColorPickerSection(strings.primaryColour, primaryColor) { primaryColor = it }
                // Optional accents use ToggleRow (not a hand-rolled label + Switch): the same layout, plus the morph track,
                // haptics and single-focus-stop TalkBack semantics every other boolean setting has.
                DsToggle(strings.customSecondary, useSecondary) { useSecondary = it }
                ExpandVisibility(useSecondary) {
                    ColorPickerSection(strings.secondaryColour, secondaryColor) { secondaryColor = it }
                }
                DsToggle(strings.customTertiary, useTertiary) { useTertiary = it }
                ExpandVisibility(useTertiary) {
                    ColorPickerSection(strings.tertiaryColour, tertiaryColor) { tertiaryColor = it }
                }
        },
        buttons = {
            MorphActionButton(
                label = strings.save,
                icon = AppIcons.Check,
                onClick = {
                    onSave(
                        CustomPaletteData(
                            id = paletteId,
                            name = name.ifBlank { strings.customPaletteName },
                            primaryArgb = primaryColor.toArgb(),
                            secondaryArgb = if (useSecondary) secondaryColor.toArgb() else null,
                            tertiaryArgb = if (useTertiary) tertiaryColor.toArgb() else null,
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                emphasis = ButtonEmphasis.Confirm,
            )
            DsButton(
                strings.cancel,
                onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        },
    )
}

internal val VibrancySteps = floatArrayOf(0.5f, 1f, 1.6f)

internal fun vibrancyIndexFor(v: Float): Int =

    VibrancySteps.indices.minByOrNull { kotlin.math.abs(VibrancySteps[it] - v) } ?: 1

/**
 * Shared by the main Appearance card and the settings-search quick-jump preview so the 3-stop
 * mapping lives in exactly one place.
 */
@Composable
internal fun VibrancySlider(appearance: SettingsStore.Appearance, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val vibrancyLabels = listOf(strings.vibrancyMuted, strings.vibrancyNormal, strings.vibrancyVivid)
    BlooSlider(
        label = strings.vibrancyLabel,
        lowerTpl = strings.lowerTpl,
        raiseTpl = strings.raiseTpl,
        valueWord = strings.valueWord,
        value = vibrancyIndexFor(appearance.vibrancy).toFloat(),
        valueRange = 0f..2f,
        steps = 1,
        readout = { vibrancyLabels[it.roundToInt().coerceIn(0, 2)] },
        snap = { it.roundToInt().coerceIn(0, 2).toFloat() },
        onValueSettled = { vm.setVibrancySoon(VibrancySteps[it.roundToInt()]) },
    )
}

@Composable
internal fun UiScaleSlider(appearance: SettingsStore.Appearance, vm: AppViewModel, label: String) {
    BlooSlider(
        label = label,
        lowerTpl = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.lowerTpl,
        raiseTpl = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.raiseTpl,
        valueWord = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.valueWord,
        value = appearance.uiScale,
        valueRange = 0.8f..1.3f,
        steps = 4,
        readout = { "${(it * 100).roundToInt()}%" },
        snap = { (it * 10).roundToInt() / 10f },
        onValueSettled = { vm.setUiScaleSoon(it) },
    )
}

/** A labelled colour picker. */
@Composable
private fun ColorPickerSection(label: String, color: Color, onColor: (Color) -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        DsText(label, role = DsTextRole.Body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ColorPickerCanvas(color, onColor, strings.saturationPickerDesc, strings.huePickerDesc, strings.hexColourLabel, strings.hexColourInvalid)
    }
}

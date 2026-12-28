package com.bloo.bluelink.ui

import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.Icons
import com.bloo.uicommon.DsLabel

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.RollingNumber

import com.bloo.uicommon.ClusterButton
import com.bloo.uicommon.ButtonCluster



import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.CHARGE_LIMIT_RANGE
import com.bloo.uicommon.BlooSlider
import com.bloo.uicommon.ButtonIcon
import com.bloo.uicommon.PrimaryTextStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.ButtonTargetHeight
import com.bloo.uicommon.ButtonIconSize
import com.bloo.uicommon.ButtonIconGap
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.ButtonPaddingH
import com.bloo.uicommon.ChipPaddingH
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.content
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import com.bloo.uicommon.BlooSize
import com.bloo.uicommon.ButtonLabelStyle
import com.bloo.uicommon.rememberLineWidth
import androidx.compose.foundation.layout.widthIn

/** How a charge limit's row is laid out in the width it has: everything on one line, the label above the two halves, or the halves on a line each too. */
internal enum class ChargeLimitForm { OneLine, LabelAbove, Stacked }

/** The roomiest [ChargeLimitForm] that needs no more than [room]: a label is never wrapped, a value never cut. All lengths in one unit. */
internal fun chargeLimitForm(room: Float, label: Float, valueHalf: Float, setHalf: Float, gap: Float): ChargeLimitForm = when {
    valueHalf + gap + label + setHalf <= room -> ChargeLimitForm.OneLine
    valueHalf + setHalf <= room -> ChargeLimitForm.LabelAbove
    else -> ChargeLimitForm.Stacked
}

/** Split pill for the charge limit: the wide half shows the value and hosts the slider; the narrow "Set ⚡" half sends. */
@Composable
internal fun ChargeLimitPill(
    label: String,
    /** The labels of all the limits shown together: they take one form, the one the longest of them needs. */
    group: List<String>,
    limit: Int,
    pending: Boolean,
    enabled: Boolean,
    icon: ImageVector = AppIcons.Bolt,
    onValueChange: (Int) -> Unit,
    onApply: () -> Unit,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val haptics = LocalHaptics.current
    val step = { onValueChange(if (limit >= 100) 50 else limit + 10) }
    val valueStyle = PrimaryTextStyle()
    val widestValue = rememberLineWidth("100%", valueStyle.copy(fontWeight = FontWeight.Bold))
    // What the two halves need side by side, so a narrow card or large text never squeezes them.
    val labelStyle = valueStyle.copy(fontWeight = FontWeight.SemiBold)
    val labelWidth = group.map { rememberLineWidth(it, labelStyle) }.max()
    val setWidth = maxOf(rememberLineWidth(strings.set, ButtonLabelStyle.copy(fontWeight = FontWeight.Bold)) + ButtonPaddingH * 2, ButtonTargetHeight)
    val valueHalf = ButtonIconSize + ButtonIconGap + widestValue + ChipPaddingH * 2
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    // Very large text: the plug or bolt says which limit it is, so its name is only spoken, and "Set" is a check mark.
    val symbols = com.bloo.uicommon.roomForTextIsNarrow()
    val form = if (symbols) ChargeLimitForm.LabelAbove else chargeLimitForm(maxWidth.value, labelWidth.value, valueHalf.value, (setWidth + BlooSize.SplitSeam).value, ButtonIconGap.value)
    val labelAbove = form != ChargeLimitForm.OneLine
    Column(Modifier.fillMaxWidth()) {
        if (labelAbove && !symbols) {
            com.bloo.uicommon.DsLabel(label)
            Spacer(Modifier.height(GapHairline))
        }
        val halves =
            listOf(
                // The value half: tapping bumps the limit one step, wrapping to 50% after 100%.
                ClusterButton(
                    onClick = step,
                    onClickHaptic = { haptics?.tick() },
                    enabled = enabled,
                    contentPadding = PaddingValues(horizontal = ChipPaddingH, vertical = com.bloo.uicommon.BlooSize.MicroGap11),
                    weight = 1f,
                    // TalkBack hears both the value and that this half is itself a stepper, distinct from "Set".
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        contentDescription = strings.chargeLimitDescTpl.replace("%1\$s", label).replace("%2\$s", limit.toString())
                        onClick(label = strings.increaseBy10) { step(); true }
                    },
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (symbols) androidx.compose.foundation.layout.Arrangement.Center else androidx.compose.foundation.layout.Arrangement.Start) {
                        ButtonIcon(icon)
                        Spacer(Modifier.width(ButtonIconGap))
                        if (symbols) Unit
                        else if (labelAbove) Spacer(Modifier.weight(1f))
                        else com.bloo.uicommon.DsLabel(label, modifier = Modifier.weight(1f))
                        // Held at the width of "100%", right-aligned, so AC and DC rows line up.
                        Box(Modifier.widthIn(min = widestValue), contentAlignment = Alignment.CenterEnd) {
                            RollingNumber(text = "$limit%", style = valueStyle, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                // "Set": sends the command; active while it is in flight.
                ClusterButton(
                    onClick = onApply,
                    onClickHaptic = { haptics?.heavy() },
                    enabled = enabled && !pending,
                    active = pending,
                    contentPadding = PaddingValues(horizontal = ButtonPaddingH),
                ) {
                    if (pending) LoadingIndicator(Modifier.size(ButtonIconSize))
                    else if (symbols) com.bloo.uicommon.BlooIcon(Icons.Filled.Check, description = strings.set)
                    else DsText(strings.set, weight = FontWeight.Bold, role = DsTextRole.Body)
                }
            )
        // The standard target height (the content padding alone fell a few dp short).
        val row = Modifier.fillMaxWidth().heightIn(min = ButtonTargetHeight)
        if (form == ChargeLimitForm.Stacked) {
            halves.forEachIndexed { i, half ->
                if (i > 0) Spacer(Modifier.height(BlooSize.SplitSeam))
                ButtonCluster(listOf(half.filling()), row)
            }
        } else {
            ButtonCluster(halves, row)
        }
        Spacer(Modifier.height(GapRow))
        BlooSlider(
            lowerTpl = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.lowerTpl,
            raiseTpl = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.raiseTpl,
            valueWord = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.valueWord,
            value = limit.toFloat(),
            valueRange = CHARGE_LIMIT_RANGE.first.toFloat()..CHARGE_LIMIT_RANGE.last.toFloat(),
            steps = 4,
            onValueChange = { onValueChange((it / 10f).roundToInt() * 10) },
            enabled = enabled,
        )
        Spacer(Modifier.height(GapHairline))
    }
    }
}

/** The same button, taking its whole line. */
private fun ClusterButton.filling() = ClusterButton(
    onClick = onClick, modifier = modifier.fillMaxWidth(), enabled = enabled, active = active,
    contentPadding = contentPadding, weight = 1f, onClickHaptic = onClickHaptic, content = content,
)

// --- The climate layout's pieces ---------------------------------------------

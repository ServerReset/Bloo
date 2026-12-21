package com.bloo.bluelink.ui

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
import androidx.compose.runtime.remember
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity

/** Split pill for the charge limit: the wide half shows the value and hosts the slider; the narrow "Set ⚡" half sends. */
@Composable
internal fun ChargeLimitPill(
    label: String,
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
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widestValue = remember(valueStyle, density) {
        with(density) { measurer.measure("100%", valueStyle.copy(fontWeight = FontWeight.Bold)).size.width.toDp() }
    }
    Column(Modifier.fillMaxWidth()) {
        ButtonCluster(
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
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        ButtonIcon(icon)
                        Spacer(Modifier.width(ButtonIconGap))
                        com.bloo.uicommon.DsLabel(label, modifier = Modifier.weight(1f))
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
                    else DsText(strings.set, weight = FontWeight.Bold, role = DsTextRole.Body)
                }
            ),
            // The standard target height (the content padding alone fell a few dp short).
            Modifier.fillMaxWidth().heightIn(min = ButtonTargetHeight),
        )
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

// --- The climate layout's pieces ---------------------------------------------

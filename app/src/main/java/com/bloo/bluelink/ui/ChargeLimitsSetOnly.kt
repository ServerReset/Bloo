package com.bloo.bluelink.ui

import com.bloo.uicommon.DsText


import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.bloo.bluelink.data.Vehicle
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.GlassAlertDialog

/**
 * Sets AC and DC charge limits on a Hyundai Canada car in 10% steps. Canadian cars do not report current limits, so it
 * starts at 80. Uses the same PIN command as the upstream app.
 */
@Composable
internal fun ChargeLimitsSetOnlyDialog(vm: AppViewModel, v: Vehicle, onDismiss: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    var ac by remember(v.vin) { mutableIntStateOf(80) }
    var dc by remember(v.vin) { mutableIntStateOf(80) }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        icon = AppIcons.Bolt,
        title = strings.chargeLimits,
        text = {
            DsText(strings.chargeLimitsSetOnlyNote)
            LimitStepper(strings.dcFastChargeLabel, dc) { dc = it }
            LimitStepper(strings.acHomeChargeLabel, ac) { ac = it }
        },
        buttons = {
            MorphTextButton(
                text = strings.setLimitsButton,
                onClick = {
                    vm.setChargeLimits(v, ac, dc)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                emphasis = ButtonEmphasis.Confirm,
            )
            MorphTextButton(strings.cancel, onDismiss, modifier = Modifier.fillMaxWidth())
        },
    )
}

/** One limit, 50 to 100 percent in tens, as the same big value and stepped slider the climate controls use. */
@Composable
private fun LimitStepper(label: String, percent: Int, onChange: (Int) -> Unit) {
    ClimateStepper(
        value = "$percent%",
        caption = label,
        big = false,
        current = percent / 10,
        range = 5..10,
        tint = MaterialTheme.colorScheme.onSurface,
        onChange = { onChange(it * 10) },
    )
}

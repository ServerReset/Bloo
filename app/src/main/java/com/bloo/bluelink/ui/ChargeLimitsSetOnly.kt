package com.bloo.bluelink.ui

import com.bloo.bluelink.design.DsText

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
import com.bloo.uicommon.RevealText

/**
 * Sets AC and DC charge limits on a Hyundai Canada car in 10% steps. Canadian cars do not report current limits, so it
 * starts at 80. Uses the same PIN command as the upstream app.
 */
@Composable
internal fun ChargeLimitsSetOnlyDialog(vm: AppViewModel, v: Vehicle, onDismiss: () -> Unit) {
    var ac by remember(v.vin) { mutableIntStateOf(80) }
    var dc by remember(v.vin) { mutableIntStateOf(80) }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        icon = AppIcons.Bolt,
        title = "Charge limits",
        text = {
            DsText("The car's current limits are not shown for Canadian cars. Set the ones you want.")
            LimitStepper("DC fast charge", dc) { dc = it }
            LimitStepper("AC (home or work)", ac) { ac = it }
        },
        buttons = {
            MorphTextButton(
                text = "Set limits",
                onClick = {
                    vm.setChargeLimits(v, ac, dc)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                emphasis = ButtonEmphasis.Confirm,
            )
            MorphTextButton("Cancel", onDismiss, modifier = Modifier.fillMaxWidth())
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

package com.bloo.bluelink.wear

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnScope
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import com.bloo.uicommon.AppIcons

/**
 * The watch's own settings as standard Wear M3 list items: a header per group and a [SwitchButton]
 * per setting. Changes the phone should keep go up through [WearLook] or [WearNotificationPrefs].
 * Face controls are changed by pressing the face's centre.
 */
internal fun TransformingLazyColumnScope.WearSettingsItems(signedIn: Boolean) {
    // One item per group: each group remembers its own switches, the way a list item owns its content.
    item(key = "settings-alerts") { AlertsSettings() }
    item(key = "settings-effects") { EffectsSettings() }
    item(key = "settings-autolock") { AutoLockSettings(signedIn) }
}

/** The alert switches, in one standard group. */
@Composable
private fun AlertsSettings() {
    val context = LocalContext.current
    val alerts = remember { WearNotificationPrefs(context) }
    var charging by remember { mutableStateOf(alerts.charging) }
    var complete by remember { mutableStateOf(alerts.chargeComplete) }
    var low by remember { mutableStateOf(alerts.lowBattery) }
    var autoLockAlert by remember { mutableStateOf(alerts.autoLock) }

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ListHeader { Text("Watch settings") }
        SettingSwitch("Charging", AppIcons.Bolt, charging) {
            charging = it; alerts.charging = it; alerts.sendToPhone(context)
        }
        SettingSwitch("Charged", AppIcons.BatteryFull, complete) {
            complete = it; alerts.chargeComplete = it; alerts.sendToPhone(context)
        }
        SettingSwitch("Low battery", AppIcons.BatteryAlert, low) {
            low = it; alerts.lowBattery = it; alerts.sendToPhone(context)
        }
        SettingSwitch("Auto lock", AppIcons.Lock, autoLockAlert) {
            autoLockAlert = it; alerts.autoLock = it; alerts.sendToPhone(context)
        }
        SettingCaption("Choose what the watch tells you.")
    }
}

/** Effects: blur, springs and text animation off, as under Battery Saver. */
@Composable
private fun EffectsSettings() {
    val context = LocalContext.current
    var reduced by remember { mutableStateOf(WearLook.reduceEffects(context)) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ListHeader { Text("Effects") }
        SettingSwitch(
            "Reduce effects", AppIcons.AutoAwesome, reduced,
            description = if (reduced) "Less motion, to save battery." else "Off by itself in Battery Saver",
        ) {
            reduced = it
            WearLook.setReduceEffects(context, it)
            WearLook.sendToPhone(context)
        }
    }
}

/** Auto lock (beta): lock the car when the wearer walks away. It needs the car's sign-in on the watch. */
@Composable
private fun AutoLockSettings(signedIn: Boolean) {
    val context = LocalContext.current
    var autoLock by remember { mutableStateOf(WearAutoLock.isEnabled(context)) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        ListHeader { Text(if (WearAutoLock.BETA) "Auto lock · Beta" else "Auto lock") }
        if (signedIn) {
            SettingSwitch("Lock when I walk away", AppIcons.Lock, autoLock) {
                autoLock = it
                WearAutoLock.setEnabled(context, it)
                WearLook.sendToPhone(context)
            }
            SettingCaption(
                if (autoLock) "On. Locks about a minute after you walk away."
                else "Uses the watch's motion. Set up Bluetooth in Bloo on your phone.",
            )
        } else {
            SettingCaption("Auto lock needs the car's sign-in. Set it up on your phone.")
        }
    }
}

/** One setting: the standard switch row, with its icon and an optional second line. */
@Composable
private fun SettingSwitch(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    description: String? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    SwitchButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        label = { Text(label) },
        secondaryLabel = description?.let { { Text(it, maxLines = 2) } },
        icon = { Icon(icon, contentDescription = null) },
    )
}

/** A quiet line under a group, in the standard type scale. */
@Composable
private fun SettingCaption(text: String) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

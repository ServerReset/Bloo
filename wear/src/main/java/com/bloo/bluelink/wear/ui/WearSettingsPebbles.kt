package com.bloo.bluelink.wear

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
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
import com.bloo.uicommon.fitRound
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.SwitchButton
import androidx.wear.compose.material3.Text
import com.bloo.uicommon.AppIcons
import androidx.lifecycle.compose.collectAsStateWithLifecycle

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
    item(key = "settings-language") { LanguageSettings() }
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

    Column(verticalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.WearTightGap), horizontalAlignment = Alignment.CenterHorizontally) {
        ListHeader(modifier = Modifier.fitRound()) { Text(LocalWearStrings.current.watchSettingsTitle) }
        SettingSwitch(LocalWearStrings.current.notifChargingWord, AppIcons.Bolt, charging) {
            charging = it; alerts.charging = it; alerts.sendToPhone(context)
        }
        SettingSwitch(LocalWearStrings.current.chargedWord, AppIcons.BatteryFull, complete) {
            complete = it; alerts.chargeComplete = it; alerts.sendToPhone(context)
        }
        SettingSwitch(LocalWearStrings.current.lowBatteryWord, AppIcons.BatteryAlert, low) {
            low = it; alerts.lowBattery = it; alerts.sendToPhone(context)
        }
        SettingSwitch(LocalWearStrings.current.autolockWord, AppIcons.Lock, autoLockAlert) {
            autoLockAlert = it; alerts.autoLock = it; alerts.sendToPhone(context)
        }
        SettingCaption(LocalWearStrings.current.chooseAlertsCaption)
    }
}

/** Effects: blur, springs and text animation off, as under Battery Saver. */
@Composable
private fun EffectsSettings() {
    val context = LocalContext.current
    var reduced by remember { mutableStateOf(WearLook.reduceEffects(context)) }
    Column(verticalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.WearTightGap), horizontalAlignment = Alignment.CenterHorizontally) {
        ListHeader(modifier = Modifier.fitRound()) { Text(LocalWearStrings.current.effectsWord) }
        SettingSwitch(
            LocalWearStrings.current.reduceEffectsWord, AppIcons.AutoAwesome, reduced,
            description = if (reduced) LocalWearStrings.current.lessMotionDesc else LocalWearStrings.current.offInBatterySaverDesc,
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
    Column(verticalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.WearTightGap), horizontalAlignment = Alignment.CenterHorizontally) {
        ListHeader(modifier = Modifier.fitRound()) { Text(if (WearAutoLock.BETA) LocalWearStrings.current.autolockBetaTitle else LocalWearStrings.current.autolockWord) }
        if (signedIn) {
            SettingSwitch(LocalWearStrings.current.lockWhenWalkAway, AppIcons.Lock, autoLock) {
                autoLock = it
                WearAutoLock.setEnabled(context, it)
                WearLook.sendToPhone(context)
            }
            SettingCaption(
                if (autoLock) LocalWearStrings.current.autolockOnCaption
                else LocalWearStrings.current.autolockOffCaption,
            )
        } else {
            SettingCaption(LocalWearStrings.current.autolockNeedsSignIn)
        }
    }
}

/** The wrist language picker: follow the system, or pin one of the shipped languages. */
@Composable
private fun LanguageSettings() {
    val context = LocalContext.current
    val strings = LocalWearStrings.current
    val current by WearLanguage.language.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.WearTightGap), horizontalAlignment = Alignment.CenterHorizontally) {
        ListHeader(modifier = Modifier.fitRound()) { Text(strings.languageWord) }
        androidx.wear.compose.material3.RadioButton(
            modifier = Modifier.fitRound(),
            selected = current.isEmpty(),
            onSelect = { WearLanguage.set(context, "") },
            label = { Text(strings.systemWord) },
            icon = { androidx.wear.compose.material3.Icon(com.bloo.uicommon.AppIcons.Language, contentDescription = null) },
        )
        wearLanguageOptions.forEach { (tag, endonym) ->
            androidx.wear.compose.material3.RadioButton(
                modifier = Modifier.fitRound(),
                selected = current == tag,
                onSelect = { WearLanguage.set(context, tag) },
                label = { Text(endonym) },
                icon = { androidx.wear.compose.material3.Icon(com.bloo.uicommon.AppIcons.Language, contentDescription = null) },
            )
        }
    }
}

/** One setting: the standard switch row, with its icon and an optional second line. */
/** A large font on the smallest face needs this many lines for a setting's explanation; Wear's default two cut it off. */
private const val SecondaryLines = 4

@Composable
private fun SettingSwitch(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    description: String? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    SwitchButton(
        modifier = Modifier.fitRound(),
        checked = checked,
        onCheckedChange = onCheckedChange,
        label = { Text(label) },
        secondaryLabel = description?.let { { Text(it, maxLines = SecondaryLines) } },
        icon = { Icon(icon, contentDescription = null) },
    )
}

/** A quiet line under a group, in the standard type scale. */
@Composable
private fun SettingCaption(text: String) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(horizontal = com.bloo.uicommon.BlooSize.MicroGap20, vertical = com.bloo.uicommon.GapHairline),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

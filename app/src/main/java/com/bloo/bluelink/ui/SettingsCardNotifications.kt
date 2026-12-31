package com.bloo.bluelink.ui

import android.annotation.SuppressLint

import com.bloo.uicommon.ToggleRow
import com.bloo.uicommon.DsGroup

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsToggle

import com.bloo.uicommon.SettingsGroup
import com.bloo.uicommon.MinutesField


import com.bloo.uicommon.PopVisible

import com.bloo.uicommon.SettingsCaption

import com.bloo.bluelink.design.DsCard

import com.bloo.bluelink.data.hasPermission
import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.autolock.AutoLockNotification
import com.bloo.bluelink.data.LiveCharge
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.isBackgroundUnrestricted
import com.bloo.bluelink.data.openLiveUpdateSettings
import com.bloo.bluelink.data.requestBackgroundUnrestricted
import com.bloo.bluelink.data.setDoorOpenMinutes
import com.bloo.bluelink.data.setNotifyAutoLock
import com.bloo.bluelink.data.setNotifyCarStarted
import com.bloo.bluelink.data.setNotifyDoor
import com.bloo.bluelink.data.setNotifyRunning
import com.bloo.bluelink.data.setNotifyService
import com.bloo.bluelink.data.setNotifyUnlocked
import com.bloo.bluelink.data.setRunningMinutes
import com.bloo.bluelink.data.setUnlockedMinutes
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapGroup
import com.bloo.bluelink.wear.WatchPresence
import com.bloo.uicommon.MorphTextButton

/**
 * Simple mode is the handful of switches most people want. Advanced adds the timing thresholds, the
 * charging notification's look, the less common alerts and the troubleshooting tools. The "Needs
 * attention" block is neither: it shows only when something is genuinely stopping an enabled alert
 * from arriving, in either mode.
 */
@Composable
@SuppressLint("InlinedApi") // The API-29/33 constants are only compared by hasPermission's own guard.
internal fun NotificationsCardContent(
    notif: SettingsStore.NotificationPrefs,
    state: UiState,
    advanced: Boolean,
    vm: AppViewModel,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    // AutoLock is configured per car and read asynchronously, so "is it on for anyone" is resolved
    // here once per garage change rather than asked of every row.
    var autoLockOn by remember { mutableStateOf(false) }
    LaunchedEffect(state.vehicles) {
        autoLockOn = state.vehicles.any { v -> runCatching { vm.autoLockConfig(v.vin).enabled }.getOrDefault(false) }
    }
    // Bumped when a permission prompt returns, so the warnings below re-check the real grant.
    var recheck by remember { mutableIntStateOf(0) }
    val activityPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { recheck++ }

    val toggles = listOf(
        notif.charging, notif.chargeComplete, notif.unlocked, notif.doorOpen, notif.service,
        notif.running, notif.carStarted, notif.autoLockAlerts,
    )
    val alertsOn = toggles.count { it }
    val status = if (alertsOn == 0) strings.alertsAllOff else strings.alertsOnTpl.replace("%1\$s", alertsOn.toString()).replace("%2\$s", toggles.size.toString())

    DsCard(strings.setupNotifTitle, Icons.Filled.Notifications, vm, status = status) {
      Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
        // The official Blue Link apps' alerts, shown as Bloo's. Needs notification access for Bloo (Android's own switch).
        val appearanceNow by vm.appearance.collectAsStateWithLifecycle()
        DsGroup(strings.mirrorBlueLinkLabel) {
          ToggleRow(
            label = strings.mirrorBlueLinkLabel,
            checked = appearanceNow.mirrorBlueLink,
            description = strings.mirrorBlueLinkDesc,
          ) { vm.setMirrorBlueLink(it) }
        }
        DsGroup(strings.chargingGroup) {
            // First: every other switch here is an alert the user hopes never fires, while this is
            // a live surface they watch on purpose while the car charges.
            DsToggle(
                strings.alertsLiveTitle,
                notif.charging,
                description = strings.liveChargingDesc,
            ) { vm.setNotifyCharging(it) }
            // The troubleshooting sits with the live notification it is about, under its toggle in the Charging group.
            PopVisible(visible = notif.charging) {
                var showTroubleshoot by remember { mutableStateOf(false) }
                MorphTextButton(
                    strings.liveNotShowing,
                    onClick = { showTroubleshoot = true },
                    icon = AppIcons.Info,
                )
                if (showTroubleshoot) LiveUpdateTroubleshootDialog(onDismiss = { showTroubleshoot = false })
            }
            DsToggle(
                strings.alertsChargeComplete,
                notif.chargeComplete,
                description = strings.chargeCompleteDesc,
            ) { vm.setNotifyChargeComplete(it) }
            DsToggle(
                strings.battery12VLow,
                notif.low12V,
                description = strings.battery12VLowDesc,
            ) { vm.setNotifyLow12V(it) }
            DsToggle(
                strings.tyrePressureWarning,
                notif.tirePressure,
                description = strings.tyrePressureDesc,
            ) { vm.setNotifyTirePressure(it) }
            val hasWatchApp by WatchPresence.hasApp.collectAsStateWithLifecycle()
            PopVisible(visible = hasWatchApp) {
                DsToggle(
                    strings.watchLowBatteryTitle,
                    notif.watchLowBattery,
                    description = strings.watchLowBatteryDesc,
                ) { vm.setNotifyWatchLowBattery(it) }
            }
        }

        DsGroup(strings.carAlertsGroup) {
            DsToggle(
                strings.alertsLeftUnlocked,
                notif.unlocked,
                description = strings.unlockedOverTpl.replace("%1\$s", notif.unlockedMinutes.toString()),
            ) { vm.persist { setNotifyUnlocked(it) } }
            PopVisible(visible = notif.unlocked && advanced) {
                MinutesField(notif.unlockedMinutes, strings.minutesBeforeAlerting, { vm.persist { setUnlockedMinutes(it) } })
            }
            DsToggle(
                strings.alertsDoorOpen,
                notif.doorOpen,
                description = strings.doorOpenOverTpl.replace("%1\$s", notif.doorOpenMinutes.toString()),
            ) { vm.persist { setNotifyDoor(it) } }
            PopVisible(visible = notif.doorOpen && advanced) {
                MinutesField(notif.doorOpenMinutes, strings.minutesBeforeAlerting, { vm.persist { setDoorOpenMinutes(it) } })
            }
            DsToggle(
                strings.alertsServiceDue,
                notif.service,
                description = strings.serviceDueDesc,
            ) { vm.persist { setNotifyService(it) } }
            PopVisible(visible = advanced) {
                Column {
                    DsToggle(
                        strings.carLeftRunning,
                        notif.running,
                        description = strings.runningOverTpl.replace("%1\$s", notif.runningMinutes.toString()),
                    ) { vm.persist { setNotifyRunning(it) } }
                    PopVisible(visible = notif.running) {
                        MinutesField(notif.runningMinutes, strings.minutesBeforeAlerting, { vm.persist { setRunningMinutes(it) } })
                    }
                    DsToggle(
                        strings.carStartedTitle,
                        notif.carStarted,
                        description = strings.carStartedDesc,
                    ) { vm.persist { setNotifyCarStarted(it) } }
                }
            }
            DsText(strings.alertsCadenceNote)
        }

        // Only worth a line for someone using AutoLock; in advanced mode it is always listed so the
        // switch can be set before AutoLock is turned on.
        PopVisible(visible = autoLockOn || advanced) {
            Column {
                SettingsGroup {
                    DsToggle(
                        strings.autolockAlertsTitle,
                        notif.autoLockAlerts,
                        description = strings.autolockAlertsDesc,
                    ) { vm.persist { setNotifyAutoLock(it) } }
                    PopVisible(visible = autoLockOn) {
                        Column {
                            SettingsCaption(
                                strings.watcherHideCaption,
                                bottomGap = GapHairline,
                            )
                            MorphTextButton(
                                strings.hideWatcherNotification,
                                onClick = { context.openChannelSettings(AutoLockNotification.CHANNEL_ID) },
                                // The tonal emphasis already pairs the container with its own legible on-colour.
                                icon = Icons.Filled.NotificationsOff,
                            )
                        }
                    }
                }
            }
        }

        // What is actually stopping an enabled alert from arriving. Read live on every pass; the
        // permission prompt bumps [recheck] so a grant clears its own warning.
        val ignored = recheck
        val backgroundBlocked = (notif.charging || autoLockOn) && !LiveCharge.isBackgroundUnrestricted(context)
        val activityBlocked = autoLockOn && !context.hasPermission(Manifest.permission.ACTIVITY_RECOGNITION, Build.VERSION_CODES.Q)
        val alarmsBlocked = autoLockOn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() != true
        val chipBlocked = notif.charging && Build.VERSION.SDK_INT >= 36 &&
            !LiveCharge.isPromotable(context)
        if (ignored >= 0 && (backgroundBlocked || activityBlocked || alarmsBlocked || chipBlocked)) {
            DsGroup(strings.needsAttentionGroup) {
                if (backgroundBlocked) {
                    AttentionRow(strings.attentionBackgroundTitle, strings.allowBackgroundActivity) {
                        LiveCharge.requestBackgroundUnrestricted(context)
                    }
                }
                if (activityBlocked) {
                    AttentionRow(strings.attentionActivityTitle, strings.allowPhysicalActivity) {
                        activityPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    }
                }
                if (alarmsBlocked) {
                    AttentionRow(strings.attentionAlarmsTitle, strings.allowAlarmsReminders) {
                        context.tryStart(
                            Intent(
                                android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                "package:${context.packageName}".toUri(),
                            ),
                        )
                    }
                }
                if (chipBlocked) {
                    AttentionRow(strings.attentionChipTitle, strings.openSystemSettings) {
                        LiveCharge.openLiveUpdateSettings(context)
                    }
                }
            }
        }
      }
    }
}

/** One fixable problem: what is wrong as a caption, the fix as a real button beneath it. */
@Composable
private fun AttentionRow(problem: String, action: String, onClick: () -> Unit) {
    SettingsCaption(problem, bottomGap = GapHairline)
    MorphTextButton(action, onClick = onClick, icon = AppIcons.Warning)
}

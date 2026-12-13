package com.bloo.bluelink.ui

import android.annotation.SuppressLint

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
    val status = if (alertsOn == 0) "All off" else "$alertsOn of ${toggles.size} on"

    DsCard("Notifications", Icons.Filled.Notifications, vm, status = status) {
      Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
        DsGroup("Charging") {
            // First: every other switch here is an alert the user hopes never fires, while this is
            // a live surface they watch on purpose while the car charges.
            DsToggle(
                "Live charging updates",
                notif.charging,
                description = "Progress, the charge limit and a Stop button.",
            ) { vm.setNotifyCharging(it) }
            // The troubleshooting sits with the live notification it is about, under its toggle in the Charging group.
            PopVisible(visible = notif.charging) {
                var showTroubleshoot by remember { mutableStateOf(false) }
                MorphTextButton(
                    "Live notification not showing?",
                    onClick = { showTroubleshoot = true },
                    icon = AppIcons.Info,
                )
                if (showTroubleshoot) LiveUpdateTroubleshootDialog(onDismiss = { showTroubleshoot = false })
            }
            DsToggle(
                "Charge complete",
                notif.chargeComplete,
                description = "When a charge session finishes.",
            ) { vm.setNotifyChargeComplete(it) }
            DsToggle(
                "12V battery low",
                notif.low12V,
                description = "When the car's 12V battery drops under 30%.",
            ) { vm.setNotifyLow12V(it) }
            DsToggle(
                "Tyre pressure warning",
                notif.tirePressure,
                description = "When the car shows a tyre-pressure warning.",
            ) { vm.setNotifyTirePressure(it) }
            val hasWatchApp by WatchPresence.hasApp.collectAsStateWithLifecycle()
            PopVisible(visible = hasWatchApp) {
                DsToggle(
                    "Low battery on watch",
                    notif.watchLowBattery,
                    description = "Your watch warns you under 20%, not charging.",
                ) { vm.setNotifyWatchLowBattery(it) }
            }
        }

        DsGroup("Car alerts") {
            DsToggle(
                "Left unlocked",
                notif.unlocked,
                description = "Unlocked for over ${notif.unlockedMinutes} min.",
            ) { vm.persist { setNotifyUnlocked(it) } }
            PopVisible(visible = notif.unlocked && advanced) {
                MinutesField(notif.unlockedMinutes, "Minutes before alerting", { vm.persist { setUnlockedMinutes(it) } })
            }
            DsToggle(
                "Door left open",
                notif.doorOpen,
                description = "Open for over ${notif.doorOpenMinutes} min.",
            ) { vm.persist { setNotifyDoor(it) } }
            PopVisible(visible = notif.doorOpen && advanced) {
                MinutesField(notif.doorOpenMinutes, "Minutes before alerting", { vm.persist { setDoorOpenMinutes(it) } })
            }
            DsToggle(
                "Service due",
                notif.service,
                description = "When the odometer passes the service interval.",
            ) { vm.persist { setNotifyService(it) } }
            PopVisible(visible = advanced) {
                Column {
                    DsToggle(
                        "Car left running",
                        notif.running,
                        description = "Running for over ${notif.runningMinutes} min.",
                    ) { vm.persist { setNotifyRunning(it) } }
                    PopVisible(visible = notif.running) {
                        MinutesField(notif.runningMinutes, "Minutes before alerting", { vm.persist { setRunningMinutes(it) } })
                    }
                    DsToggle(
                        "Car started",
                        notif.carStarted,
                        description = "Each time the engine starts.",
                    ) { vm.persist { setNotifyCarStarted(it) } }
                }
            }
            DsText("About every 30 minutes, and never while a car is driving.")
        }

        // Only worth a line for someone using AutoLock; in advanced mode it is always listed so the
        // switch can be set before AutoLock is turned on.
        PopVisible(visible = autoLockOn || advanced) {
            Column {
                SettingsGroup {
                    DsToggle(
                        "AutoLock alerts",
                        notif.autoLockAlerts,
                        description = "When AutoLock locks the car, or would have.",
                    ) { vm.persist { setNotifyAutoLock(it) } }
                    PopVisible(visible = autoLockOn) {
                        Column {
                            SettingsCaption(
                                "AutoLock's watcher notification can be hidden in Android's settings.",
                                bottomGap = GapHairline,
                            )
                            MorphTextButton(
                                "Hide watcher notification",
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
            DsGroup("Needs attention") {
                if (backgroundBlocked) {
                    AttentionRow("Alerts may not arrive with the app closed", "Allow background activity") {
                        LiveCharge.requestBackgroundUnrestricted(context)
                    }
                }
                if (activityBlocked) {
                    AttentionRow("AutoLock can't tell you've walked away", "Allow physical activity") {
                        activityPermission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    }
                }
                if (alarmsBlocked) {
                    AttentionRow("AutoLock may lock late", "Allow alarms & reminders") {
                        context.tryStart(
                            Intent(
                                android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                "package:${context.packageName}".toUri(),
                            ),
                        )
                    }
                }
                if (chipBlocked) {
                    AttentionRow("Charging bar isn't reaching the status bar", "Open system settings") {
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

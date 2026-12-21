package com.bloo.bluelink.ui

import com.bloo.bluelink.data.Screen

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsToggle
import com.bloo.uicommon.DsGroup

import com.bloo.uicommon.SettingsGroup


import com.bloo.bluelink.design.DsCard

import com.bloo.uicommon.segmentsOf
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bloo.bluelink.data.LockTiming
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.setBiometricLock
import com.bloo.bluelink.data.setLockTiming
import com.bloo.uicommon.AppIcons
import com.bloo.bluelink.data.BootGate
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.PopVisible
import com.bloo.uicommon.SettingsSegmentedRow

/** The "Security" card: the app lock, which the phone's own lock unlocks. */
@Composable
internal fun SecurityCardContent(
    vm: AppViewModel,
    canBio: Boolean,
    context: Context,
    appearance: SettingsStore.Appearance,
    advanced: Boolean = false,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val locked = canBio && appearance.biometricLock
    // The app has no PIN of its own: the phone's lock (fingerprint, face, PIN, pattern or password) is the lock.
    val timingWord = when (appearance.lockTiming) {
        LockTiming.OFF -> strings.lockTimingOff
        LockTiming.SCREEN_OFF -> strings.lockTimingScreenOff
        LockTiming.IMMEDIATE -> strings.lockTimingImmediate
    }
    val status = when {
        !canBio -> strings.setScreenLockStatus
        locked -> strings.lockedStatusTpl.replace("%1\$s", timingWord)
        else -> strings.notLockedStatus
    }
    DsCard(strings.securityTitle, AppIcons.Lock, vm, status = status) {
        Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            DsGroup(strings.appLockEntryTitle) {
                if (canBio) {
                    AppLockRow(appearance, vm, context)
                } else {
                    // No screen lock on the phone: there is nothing for the app to unlock with, so say so plainly.
                    DsText(strings.usesPhoneLockCaption, role = DsTextRole.Caption)
                }
            }
            PopVisible(visible = advanced) {
                SettingsGroup {
                var requireAuth by remember { mutableStateOf(BootGate.enabled(context)) }
                DsToggle(
                    strings.signInAfterRestart,
                    requireAuth,
                    description = strings.signInAfterRestartDesc,
                ) {
                    requireAuth = it
                    BootGate.setEnabled(context, it)
                }
                }
            }
        }
    }
}

/**
 * The app-lock control: Off / Screen off / Immediate. Shared by the Security card and settings
 * search, so the two can never disagree about what turning the lock off means.
 */
@Composable
internal fun AppLockRow(appearance: SettingsStore.Appearance, vm: AppViewModel, context: Context) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val lockOn = appearance.biometricLock
    SettingsSegmentedRow(
        label = strings.askPhoneLockLabel,
        options = segmentsOf("off" to strings.lockTimingOff, "screen_off" to strings.lockTimingScreenOff, "immediate" to strings.lockTimingImmediate),
        selectedKey = when {
            !lockOn -> "off"
            appearance.lockTiming == LockTiming.IMMEDIATE -> "immediate"
            else -> "screen_off"
        },
        onSelect = { key ->
            val activity = context.findFragmentActivity()
            if (key == "off") {
                if (activity == null) {
                    vm.reportInfo(strings.bioVerifyFailedStillOn)
                } else {
                    showBiometricPrompt(
                        activity = activity,
                        title = strings.bioPromptOffTitle,
                        subtitle = strings.bioPromptOffSubtitle,
                        onSuccess = { vm.setBiometricLock(false) },
                        onError = { },
                    )
                }
            } else {
                val timing = if (key == "immediate") LockTiming.IMMEDIATE else LockTiming.SCREEN_OFF
                if (lockOn) {
                    vm.setLockTiming(timing)
                } else if (activity == null) {
                    vm.reportInfo(strings.bioVerifyFailedNotOn)
                } else {
                    showBiometricPrompt(
                        activity = activity,
                        title = strings.bioPromptTitle,
                        subtitle = strings.bioPromptSubtitle,
                        onSuccess = {
                            vm.setBiometricLock(true)
                            vm.setLockTiming(timing)
                        },
                        onError = { },
                    )
                }
            }
        },
    )
}

/** The words of the app-lock prompt that turns the lock on, said the same way in onboarding and in Settings. */

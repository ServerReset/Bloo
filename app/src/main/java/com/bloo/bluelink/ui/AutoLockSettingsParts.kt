package com.bloo.bluelink.ui

import com.bloo.uicommon.DialogButton
import com.bloo.uicommon.DsGroup
import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.ListButton

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole



import com.bloo.uicommon.SectionDivider




import com.bloo.uicommon.StatusRow

import com.bloo.bluelink.autolock.AutoLockOutcome
import com.bloo.bluelink.autolock.SkipReason
import com.bloo.bluelink.data.hasPermission
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bloo.bluelink.autolock.PairedDevice
import com.bloo.bluelink.autolock.DetectionState
import com.bloo.uicommon.StepRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.bloo.uicommon.GlassAlertDialog

/**
 * The first-car setup: four rows in the order they must happen, each with its state and the action that clears it.
 * Later rows are disabled until earlier ones are done.
 */
@Composable
internal fun AutoLockSetup(
    carName: String,
    bluetoothOk: Boolean,
    notificationsOk: Boolean,
    backgroundOk: Boolean,
    watcherHidden: Boolean,
    deviceName: String?,
    onRequestPermissions: () -> Unit,
    onAllowBackground: () -> Unit,
    onChooseDevice: () -> Unit,
    onHideWatcher: () -> Unit,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val permissionsOk = bluetoothOk && notificationsOk
    DsGroup(strings.autolockTitle, description = strings.autolockGroupDescTpl.replace("%1\$s", carName)) {
        DsCaption(
            strings.autolockFinishSteps,
        )
        SectionDivider()

        StepRow(strings.stepBluetoothPermission, if (bluetoothOk) strings.grantedWord else strings.notGrantedWord)
        DsCaption(strings.bluetoothCaption)
        MorphTextButton(
            if (bluetoothOk) strings.grantedWord else strings.allowBluetooth,
            enabled = !bluetoothOk,
            onClick = onRequestPermissions,
        )

        StepRow(strings.stepNotifications, if (notificationsOk) strings.allowedWord else strings.notAllowedWord)
        DsCaption(strings.notificationsCaption)
        MorphTextButton(
            if (notificationsOk) strings.allowedWord else strings.allowNotifications,
            enabled = !notificationsOk,
            onClick = onRequestPermissions,
        )

        StepRow(strings.stepBackgroundActivity, if (backgroundOk) strings.unrestrictedWord else strings.restrictedWord)
        DsCaption(strings.backgroundCaption)
        MorphTextButton(strings.allowBackgroundActivity, enabled = !backgroundOk, onClick = onAllowBackground)

        StepRow(strings.stepCarBluetooth, deviceName ?: strings.notSetWord)
        DsCaption(strings.pickHeadUnitCaption)
        MorphTextButton(
            if (deviceName == null) strings.chooseDevice else strings.changeDevice,
            enabled = permissionsOk && backgroundOk,
            onClick = onChooseDevice,
        )

        SectionDivider()

        // Optional and last: the watcher notification is the only sign AutoLock runs, so hiding it is the user's call.
        StepRow(strings.stepWatcherNotification, if (watcherHidden) strings.hiddenWord else strings.showingWord)
        DsCaption(strings.watcherCaption)
        MorphTextButton(
            strings.hideWatcherNotification,
            enabled = !watcherHidden,
            onClick = onHideWatcher,
            icon = Icons.Filled.NotificationsOff,
        )
    }
}

/** The paired Bluetooth devices as a dialog, to choose the one that is the car's; [onPick] gets the chosen device. */
@Composable
internal fun BluetoothDevicePicker(vm: AppViewModel, onPick: (PairedDevice) -> Unit, onDismiss: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val devices = remember { vm.pairedBluetoothDevices() }
    // GlassAlertDialog (Ambient.kt), like every other dialog.
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        icon = Icons.Filled.Bluetooth,
        title = strings.chooseCarBluetoothTitle,
        text = {
            if (devices.isEmpty()) {
                DsText(
                    strings.noPairedDevices,
                    role = DsTextRole.Secondary,
                )
            } else {
                // The paired-device list is a handful of rows, not a feed.
                devices.forEach { device ->
                    ListButton(title = device.name, subtitle = device.address, onClick = { onPick(device) })
                }
            }
        },
        buttons = { DialogButton(strings.close, onDismiss) },
    )
}

internal fun AutoLockOutcome.text(strings: com.bloo.bluelink.ui.strings.BlooStrings, args: List<String>): String = when (this) {
    AutoLockOutcome.CANT_DETECT_WALKING -> strings.autolockOutcomeCantDetect
    AutoLockOutcome.SKIPPED_NO_WALK -> strings.autolockOutcomeSkippedNoWalk
    AutoLockOutcome.SKIPPED_BESIDE -> strings.autolockOutcomeSkippedBeside
    AutoLockOutcome.SKIPPED_ALREADY_LOCKING -> strings.autolockOutcomeSkippedAlreadyLocking
    AutoLockOutcome.SKIP_POLICY -> strings.autolockOutcomeSkipPolicyTpl.replace("%1\$s", skipReasonText(strings, args.firstOrNull()))
    AutoLockOutcome.LOCKED -> strings.autolockOutcomeLocked
    AutoLockOutcome.DRY_RUN -> strings.autolockOutcomeDryRun
    AutoLockOutcome.ERROR_NOT_FOUND -> strings.autolockOutcomeErrorNotFound
    AutoLockOutcome.ERROR_STATUS -> strings.autolockOutcomeErrorStatus
    AutoLockOutcome.ERROR_STATUS_DETAIL -> strings.autolockOutcomeErrorStatusDetailTpl.replace("%1\$s", args.firstOrNull().orEmpty())
    AutoLockOutcome.ERROR_GENERIC -> strings.autolockOutcomeErrorGenericTpl.replace("%1\$s", args.firstOrNull().orEmpty())
    AutoLockOutcome.ERROR_LOCK_FAILED -> strings.autolockOutcomeErrorLockFailedTpl
        .replace("%1\$s", args.getOrNull(0).orEmpty())
        .replace("%2\$s", args.getOrNull(1).orEmpty())
}

/** The policy skip reason in the active language; an unknown kind falls back to the canonical English sentence slot. */
private fun skipReasonText(strings: com.bloo.bluelink.ui.strings.BlooStrings, kindName: String?): String = when (kindName) {
    SkipReason.ALREADY_LOCKED.name -> strings.autolockSkipReasonAlreadyLocked
    SkipReason.ENGINE_RUNNING.name -> strings.autolockSkipReasonEngineRunning
    SkipReason.CAR_MOVING.name -> strings.autolockSkipReasonCarMoving
    else -> kindName.orEmpty()
}

internal fun DetectionState.label(strings: com.bloo.bluelink.ui.strings.BlooStrings): String = when (this) {
    DetectionState.IDLE -> strings.detectionIdle
    DetectionState.ARMED -> strings.detectionArmed
    DetectionState.CONFIRMING -> strings.detectionConfirming
    DetectionState.GRACE -> strings.detectionGrace
    DetectionState.VERIFYING -> strings.detectionVerifying
    DetectionState.LOCKING -> strings.detectionLocking
    DetectionState.LOCKED -> strings.locked
    DetectionState.SKIPPED -> strings.detectionSkipped
    DetectionState.ABORTED -> strings.detectionCancelled
    DetectionState.ERROR -> strings.detectionError
}

/**
 * "Stay unlocked while you're beside it": after a walk is detected, reads the phone's location once and holds the lock
 * while it is beside the car (see WalkAwayGeometry). That needs background location on Android 10+, asked only on
 * request behind its own explanation (the prominent disclosure Google Play requires).
 */
@Composable
internal fun AutoLockBesideCarRow(carName: String) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    var recheck by remember { mutableIntStateOf(0) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) recheck++ }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val fineOk = remember(recheck) { context.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) }
    val backgroundOk = remember(recheck) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || context.hasPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    }
    // The Play build withholds background location until Play approves its declaration (app/src/play/AndroidManifest.xml);
    // requesting an undeclared permission is silently refused.
    val declared = remember {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(android.content.pm.PackageManager.GET_PERMISSIONS.toLong()),
                )
            } else {
                // The flags form needs API 33; the int flag is the only spelling below it.
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
            }
            info.requestedPermissions?.contains(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == true
        }.getOrDefault(false)
    }
    var showDisclosure by remember { mutableStateOf(false) }
    val backgroundLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { recheck++ }
    // Android asks for "while using the app" first; "all the time" can only be asked for after that (on 11+ it opens the setting).
    val fineLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        recheck++
        if (granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    }

    SectionDivider()
    if (!declared) {
        StatusRow(strings.besideCarTitle, strings.comingSoonWord)
        DsCaption(strings.besideCarCaptionTpl.replace("%1\$s", carName))
        return
    }
    StatusRow(strings.besideCarTitle, if (fineOk && backgroundOk) strings.on else strings.off)
    DsCaption(
        if (fineOk && backgroundOk) {
            strings.besideCarOnCaptionTpl.replace("%1\$s", carName)
        } else {
            strings.besideCarOffCaptionTpl.replace("%1\$s", carName)
        },
    )
    if (!(fineOk && backgroundOk)) {
        MorphTextButton(strings.turnOnButton, onClick = { showDisclosure = true })
    }

    if (showDisclosure) {
        GlassAlertDialog(
            onDismissRequest = { showDisclosure = false },
            icon = AppIcons.Info,
            title = strings.locationDisclosureTitle,
            text = {
                DsText(
                    strings.locationDisclosureBody1Tpl.replace("%1\$s", carName),
                    role = DsTextRole.Secondary,
                )
                Spacer(Modifier.height(GapGroup))
                DsText(
                    strings.locationDisclosureBody2,
                    role = DsTextRole.Secondary,
                )
            },
            buttons = {
                DialogButton(strings.continueButton, {
                    showDisclosure = false
                    if (!fineOk) {
                        fineLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }
                }, ButtonEmphasis.Confirm)
                DialogButton(strings.notNow, { showDisclosure = false })
            },
        )
    }
}

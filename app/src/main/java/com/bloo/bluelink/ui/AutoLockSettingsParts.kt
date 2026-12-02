package com.bloo.bluelink.ui

import com.bloo.bluelink.data.hasPermission
import android.Manifest
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.autolock.AutoLockConfig
import com.bloo.bluelink.autolock.AutoLockNotification
import com.bloo.bluelink.autolock.PairedDevice
import com.bloo.bluelink.autolock.DetectionState
import com.bloo.bluelink.data.LiveCharge
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.autoLockConfig
import com.bloo.bluelink.data.isBackgroundUnrestricted
import com.bloo.bluelink.data.requestBackgroundUnrestricted
import com.bloo.bluelink.data.setAutoLockConfig
import com.bloo.uicommon.BlooSlider
import com.bloo.uicommon.SecondaryTextStyle
import com.bloo.uicommon.StepRow
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.MorphTextButton
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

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
    val permissionsOk = bluetoothOk && notificationsOk
    SettingsGroup("AutoLock") {
        BodySmallText("Locks $carName when you walk away.")
        BodySmallText(
            "Finish these four steps to turn it on.",
        )
        SectionDivider()

        StepRow("1. Bluetooth permission", if (bluetoothOk) "Granted" else "Not granted")
        BodySmallText("Lets Bloo see the car disconnect.")
        MorphTextButton(
            if (bluetoothOk) "Granted" else "Allow Bluetooth",
            enabled = !bluetoothOk,
            onClick = onRequestPermissions,
        )

        StepRow("2. Notifications", if (notificationsOk) "Allowed" else "Not allowed")
        BodySmallText("Shows progress. Optional.")
        MorphTextButton(
            if (notificationsOk) "Allowed" else "Allow notifications",
            enabled = !notificationsOk,
            onClick = onRequestPermissions,
        )

        StepRow("3. Background activity", if (backgroundOk) "Unrestricted" else "Restricted")
        BodySmallText("Stops Android pausing AutoLock.")
        MorphTextButton("Allow background activity", enabled = !backgroundOk, onClick = onAllowBackground)

        StepRow("4. Car Bluetooth device", deviceName ?: "Not set")
        BodySmallText("Pick the car's head unit, not your phone.")
        MorphTextButton(
            if (deviceName == null) "Choose device" else "Change device",
            enabled = permissionsOk && backgroundOk,
            onClick = onChooseDevice,
        )

        SectionDivider()

        // Optional and last: the watcher notification is the only sign AutoLock runs, so hiding it is the user's call.
        StepRow("Watcher notification", if (watcherHidden) "Hidden" else "Showing")
        BodySmallText("A quiet notification while AutoLock runs.")
        MorphTextButton(
            "Hide watcher notification",
            enabled = !watcherHidden,
            onClick = onHideWatcher,
            icon = Icons.Filled.NotificationsOff,
        )
    }
}

/** The paired Bluetooth devices as a dialog, to choose the one that is the car's; [onPick] gets the chosen device. */
@Composable
internal fun BluetoothDevicePicker(vm: AppViewModel, onPick: (PairedDevice) -> Unit, onDismiss: () -> Unit) {
    val devices = remember { vm.pairedBluetoothDevices() }
    // GlassAlertDialog (Ambient.kt), like every other dialog.
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        icon = Icons.Filled.Bluetooth,
        title = "Choose the car's Bluetooth device",
        text = {
            if (devices.isEmpty()) {
                RevealText(
                    "No paired Bluetooth devices. Pair your car first.",
                    style = SecondaryTextStyle(),
                )
            } else {
                // The paired-device list is a handful of rows, not a feed.
                devices.forEach { device ->
                    ListButton(title = device.name, subtitle = device.address, onClick = { onPick(device) })
                }
            }
        },
        buttons = { DialogButton("Close", onDismiss) },
    )
}

internal fun DetectionState.label(): String = when (this) {
    DetectionState.IDLE -> "Idle"
    DetectionState.ARMED -> "Watching for you to leave"
    DetectionState.CONFIRMING -> "Confirming you left"
    DetectionState.GRACE -> "Locking soon"
    DetectionState.VERIFYING -> "Checking the car"
    DetectionState.LOCKING -> "Locking"
    DetectionState.LOCKED -> "Locked"
    DetectionState.SKIPPED -> "Skipped"
    DetectionState.ABORTED -> "Cancelled"
    DetectionState.ERROR -> "Error"
}

/**
 * "Stay unlocked while you're beside it": after a walk is detected, reads the phone's location once and holds the lock
 * while it is beside the car (see WalkAwayGeometry). That needs background location on Android 10+, asked only on
 * request behind its own explanation (the prominent disclosure Google Play requires).
 */
@Composable
internal fun AutoLockBesideCarRow(carName: String) {
    val context = LocalContext.current
    var recheck by remember { mutableStateOf(0) }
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
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
                .requestedPermissions?.contains(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == true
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
        StatusRow("Stay unlocked while you're beside it", "Coming soon")
        BodySmallText("Will hold the lock while you're still next to $carName. Not in this version yet.")
        return
    }
    StatusRow("Stay unlocked while you're beside it", if (fineOk && backgroundOk) "On" else "Off")
    BodySmallText(
        if (fineOk && backgroundOk) {
            "If you're still next to $carName when the countdown ends, it waits until you step away."
        } else {
            "Needs your location all the time, so AutoLock can tell you're still next to $carName (unloading, children getting out)."
        },
    )
    if (!(fineOk && backgroundOk)) {
        MorphTextButton("Turn on", onClick = { showDisclosure = true })
    }

    if (showDisclosure) {
        GlassAlertDialog(
            onDismissRequest = { showDisclosure = false },
            icon = AppIcons.Info,
            title = "Use your location for AutoLock?",
            text = {
                RevealText(
                    "Bloo collects your phone's location to hold AutoLock back while you're still beside $carName, even when " +
                        "Bloo is closed or not in use.",
                    style = SecondaryTextStyle(),
                )
                Spacer(Modifier.height(GapGroup))
                RevealText(
                    "It reads it once, only after you've walked away from the car, compares it with where the car is, and keeps " +
                        "nothing. It is never shared or sent anywhere. Android will ask you to allow location \"all the time\".",
                    style = SecondaryTextStyle(),
                )
            },
            buttons = {
                DialogButton("Continue", {
                    showDisclosure = false
                    if (!fineOk) {
                        fineLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }
                }, ButtonEmphasis.Confirm)
                DialogButton("Not now", { showDisclosure = false })
            },
        )
    }
}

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
 * The AutoLock countdown's bounds: 0 to 30 in 5s steps. A countdown of 0 simply does not run (see AutoLockController's
 * `for (remaining in graceSeconds downTo 1)`).
 */
private const val GraceMinSeconds = 0
private const val GraceMaxSeconds = 30

/**
 * AutoLock's per-car Settings section, in two shapes decided by the app, not this car:
 *  - **Setup**, on the first car: the four app-wide prerequisites (Bluetooth and notification permissions, background
 *    exemption, watcher notification) in order, and nothing else, because an enabled AutoLock that cannot run fails
 *    silently and reads as broken.
 *  - **Settings**, for every car once the first is set up.
 */
@Composable
internal fun AutoLockSettingsGroup(v: Vehicle, vm: AppViewModel, gen5w: Boolean = false) {
    val context = LocalContext.current
    var config by remember(v.vin) { mutableStateOf<AutoLockConfig?>(null) }
    // Whether this is the app's first AutoLock car (setup flow vs settings), read from the store so a second car is never
    // re-asked. Set first in the config's effect, so setup is never preceded by a frame of settings.
    var firstCar by remember(v.vin) { mutableStateOf(false) }
    LaunchedEffect(v.vin) {
        firstCar = !vm.autoLockConfiguredElsewhere(v.vin)
        config = vm.autoLockConfig(v.vin)
    }
    val current = config ?: return

    // The exemption and channel are granted in system screens, so re-read them on every return or the steps never clear.
    var recheck by remember(v.vin) { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) recheck++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val backgroundOk = remember(recheck) {
        runCatching { LiveCharge.isBackgroundUnrestricted(context) }.getOrDefault(true)
    }
    // The watcher's own channel (bloo_autolock), not the events one (bloo_autolock_events_v1). Read back so the step clears.
    val watcherHidden = remember(recheck) {
        runCatching {
            context.getSystemService(NotificationManager::class.java)
                ?.getNotificationChannel(AutoLockNotification.CHANNEL_ID)
                ?.importance == NotificationManager.IMPORTANCE_NONE
        }.getOrDefault(false)
    }

    fun granted(permission: String) = context.hasPermission(permission)

    fun update(new: AutoLockConfig) {
        config = new
        vm.setAutoLockConfig(v.vin, new)
    }

    val bluetoothOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        granted(Manifest.permission.BLUETOOTH_CONNECT)
    val notificationsOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        granted(Manifest.permission.POST_NOTIFICATIONS)

    var showDevicePicker by remember { mutableStateOf(false) }

    val showSetup = firstCar && !(bluetoothOk && notificationsOk && backgroundOk && current.isUsable)

    val bluetoothConnectLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) showDevicePicker = true }
    // Motion is a soft confirmation (see AutoLockController), so ACTIVITY_RECOGNITION is requested but not gating.
    val corePermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(Manifest.permission.BLUETOOTH_CONNECT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }
    val corePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { /* no-op: every dependent feature checks for itself. */ }

    /** The watcher notification lives on its own channel, so hiding it is a system-screen trip. */
    fun openWatcherChannel() {
        context.openChannelSettings(AutoLockNotification.CHANNEL_ID)
    }

    if (showSetup) {
        AutoLockSetup(
            carName = v.name,
            bluetoothOk = bluetoothOk,
            notificationsOk = notificationsOk,
            backgroundOk = backgroundOk,
            watcherHidden = watcherHidden,
            deviceName = current.deviceName,
            onRequestPermissions = { corePermissionLauncher.launch(corePermissions.toTypedArray()) },
            onAllowBackground = { LiveCharge.requestBackgroundUnrestricted(context) },
            onChooseDevice = {
                if (bluetoothOk) showDevicePicker = true
                else bluetoothConnectLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
            },
            onHideWatcher = { openWatcherChannel() },
        )
    } else {
        // Without BLUETOOTH_CONNECT AutoLock cannot see a disconnect, so it asks at once when on, for any car.
        LaunchedEffect(current.enabled, bluetoothOk) {
            if (current.enabled && !bluetoothOk) bluetoothConnectLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
        AutoLockSettings(current, v, vm, gen5w, backgroundOk) { update(it) }
    }

    if (showDevicePicker) {
        BluetoothDevicePicker(
            vm,
            onPick = { device ->
                // Choosing a device is what enables AutoLock for this car (the toggle appears only after). Dry run is off: the car
                // really locks.
                update(current.copy(deviceAddress = device.address, deviceName = device.name, enabled = true, dryRun = false))
                showDevicePicker = false
            },
            onDismiss = { showDevicePicker = false },
        )
    }
}

/**
 * The first-car setup: four rows in the order they must happen, each with its state and the action that clears it.
 * Later rows are disabled until earlier ones are done.
 */
@Composable
private fun AutoLockSetup(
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

/** The real controls, for every car once the first one has been set up. */
@Composable
private fun AutoLockSettings(
    current: AutoLockConfig,
    v: Vehicle,
    vm: AppViewModel,
    gen5w: Boolean,
    backgroundOk: Boolean,
    update: (AutoLockConfig) -> Unit,
) {
    val context = LocalContext.current
    var showDevicePicker by remember { mutableStateOf(false) }
    // Drags locally and persists once on settle, not a DataStore write per frame.
    var grace by remember(current.graceSeconds) { mutableFloatStateOf(current.graceSeconds.toFloat()) }
    val notificationsOk = context.hasPermission(Manifest.permission.POST_NOTIFICATIONS, Build.VERSION_CODES.TIRAMISU)

    SettingsGroup("AutoLock") {
        BodySmallText(
            "Locks ${v.name} when you walk away, using the car's Bluetooth to tell you've left.",
        )
        ToggleRow(
            "Enabled",
            current.enabled,
            description = if (current.enabled) {
                "On: locks ${v.name} when you walk away."
            } else {
                "Off: never locks ${v.name} by itself."
            },
            onChange = { update(current.copy(enabled = it)) },
        )

        // AutoLock's notification controls live in Settings -> Notifications, next to every other alert reason.
        if (current.enabled) {
            StatusRow("Car Bluetooth device", current.deviceName ?: "Not set")
            MorphTextButton(
                "Change device",
                onClick = { showDevicePicker = true },
            )

            // Reliability prompts in order of importance: Doze suspends the disconnect reaction, and a missing notification
            // permission makes every step silent.
            if (!backgroundOk) {
                BodySmallText(
                    "Needed so it can lock after you walk away.",
                )
                MorphTextButton(
                    "Allow background activity",
                    onClick = { LiveCharge.requestBackgroundUnrestricted(context) },
                )
            } else if (!notificationsOk) {
                BodySmallText(
                    "Without it, locking happens silently.",
                )
            }

            // Spelled out because the grace period is additional to Android's own walk-away confirmation (usually 10-20 s).
            BodySmallText(
                "Android confirms you've left first: usually 10 to 15 seconds.",
            )
            BlooSlider(
                label = "Grace period",
                readout = { "${it.roundToInt()}s" },
                value = grace,
                valueRange = GraceMinSeconds.toFloat()..GraceMaxSeconds.toFloat(),
                // 5s steps across the (short) range, so every stop is a distinct, low delay.
                steps = (GraceMaxSeconds - GraceMinSeconds) / 5 - 1,
                onValueChange = { grace = it },
                onValueSettled = { update(current.copy(graceSeconds = it.roundToInt())) },
            )
            val graceNow = grace.roundToInt()
            BodySmallText(
                if (graceNow == 0) {
                    "Locks right after that."
                } else {
                    "Then it waits ${graceNow}s more."
                },
            )
            if (gen5w) {
                BodySmallText(
                    "Gen 5W head units are slow to lock, so most of the delay is theirs. Lower the grace period to lock sooner.",
                )
            }

            AutoLockBesideCarRow(v.name)

            ToggleRow(
                "Wait for a walk",
                current.requireWalk,
                description = if (current.requireWalk) {
                    "On: locks only once your phone senses you walking away."
                } else {
                    "Off: locks when the car's Bluetooth disconnects, after the countdown."
                },
            ) { update(current.copy(requireWalk = it)) }

            ToggleRow(
                "Dry run (testing mode)",
                current.dryRun,
                description = if (current.dryRun) {
                    "On: runs everything, never locks."
                } else {
                    "Off: locks for real."
                },
            ) { update(current.copy(dryRun = it)) }

            // Trying it out lives with the settings it exercises.
            SectionDivider()
            MorphTextButton(
                "Simulate leaving",
                enabled = current.isUsable,
                onClick = { vm.simulateAutoLockLeaving(v) },
            )

            // The shared StatusChip (Widgets.kt): a detection state is the same kind of readout as an update state.
            val evalStates by vm.autoLockState.collectAsStateWithLifecycle()
            evalStates[v.vin]?.takeIf { it.detection != DetectionState.IDLE }?.let { s ->
                StatusChip(
                    text = "${s.detection.label()}" +
                        if (s.detection == DetectionState.GRACE && s.graceRemaining > 0) " · ${s.graceRemaining}s" else "",
                    tint = MaterialTheme.colorScheme.primary,
                )
                // The detection says what happened; this says why (a skip and a failure otherwise look like nothing).
                s.lastOutcome?.let { BodySmallText(it) }
            }
        }
    }

    if (showDevicePicker) {
        BluetoothDevicePicker(
            vm,
            onPick = { device ->
                update(current.copy(deviceAddress = device.address, deviceName = device.name))
                showDevicePicker = false
            },
            onDismiss = { showDevicePicker = false },
        )
    }
}

/** The paired Bluetooth devices as a dialog, to choose the one that is the car's; [onPick] gets the chosen device. */
@Composable
private fun BluetoothDevicePicker(vm: AppViewModel, onPick: (PairedDevice) -> Unit, onDismiss: () -> Unit) {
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

private fun DetectionState.label(): String = when (this) {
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
private fun AutoLockBesideCarRow(carName: String) {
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

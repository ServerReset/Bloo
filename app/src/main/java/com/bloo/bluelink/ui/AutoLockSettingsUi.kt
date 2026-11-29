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
 * The AutoLock countdown's own bounds: 0 (lock the moment the walk-away is confirmed) up to 30, in 5s
 * steps -- 0, 5, 10, 15, 20, 25, 30.
 *
 * Was 5..45. The long end was never useful -- 45s of standing there -- and the short end excluded the
 * people who want no wait at all, which the evaluation handles cleanly: a countdown of 0 simply does
 * not run (see AutoLockController's `for (remaining in graceSeconds downTo 1)`).
 */
private const val GraceMinSeconds = 0
private const val GraceMaxSeconds = 30

/**
 * AutoLock's per-car Settings section, in two shapes.
 *
 * Which shape you get is decided by the APP, not by this car. AutoLock needs four things that are
 * app-wide -- a Bluetooth permission, a notification permission, the background exemption, and the
 * watcher notification dealt with -- and they only have to be asked for once. So:
 *
 *  - **Setup**, on the first car to turn AutoLock on: the four things, in the order they have to
 *    happen, each showing its own state and the action that clears it. Nothing else is in the
 *    section. Not the toggle, not the grace slider, not the dry-run switch -- because an enabled
 *    AutoLock that cannot run is the one state that produces NOTHING at all: no trigger, no
 *    notification, no command, and no line saying why. That is indistinguishable from the feature
 *    being broken, and it is how it gets reported. The device row the user had scrolled past was the
 *    answer every time.
 *  - **Settings**, for every car once the first one is set up.
 */
@Composable
internal fun AutoLockSettingsGroup(v: Vehicle, vm: AppViewModel, gen5w: Boolean = false) {
    val context = LocalContext.current
    var config by remember(v.vin) { mutableStateOf<AutoLockConfig?>(null) }
    // Whether this is the app's FIRST car to have AutoLock set up, which is what decides whether the
    // section is the setup flow or the settings. Read from the store rather than from this car alone,
    // so a second car is never asked for permissions the app already has.
    //
    // Set in the SAME effect as the config, and first: the section renders nothing until `config`
    // lands (see the `?: return` below), so reading this here means the setup flow is never preceded
    // by a frame of the settings it replaces.
    var firstCar by remember(v.vin) { mutableStateOf(false) }
    LaunchedEffect(v.vin) {
        firstCar = !vm.autoLockConfiguredElsewhere(v.vin)
        config = vm.autoLockConfig(v.vin)
    }
    val current = config ?: return

    // The background exemption and the notification channel are granted in SYSTEM screens, so re-read
    // them every time we come back to Settings instead of only once -- otherwise the "allow
    // background" and "hide the watcher" steps never clear.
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
    // The watcher's own channel, NOT the events one: bloo_autolock is the quiet "AutoLock is on"
    // notification, and hiding it leaves the "your car was locked" notice (bloo_autolock_events_v1)
    // alone. Read back, so the step clears itself once it has been done.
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
    // Motion is a soft confirmation (it promotes the evaluation early when it fires, and is simply
    // skipped when it doesn't -- see AutoLockController), so ACTIVITY_RECOGNITION is requested
    // alongside the other permissions but is not gating.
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
        // AutoLock cannot see a car's Bluetooth disconnect without BLUETOOTH_CONNECT, so when it is on and the permission is missing it
        // asks at once, for any car, not only during first-car setup.
        LaunchedEffect(current.enabled, bluetoothOk) {
            if (current.enabled && !bluetoothOk) bluetoothConnectLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
        AutoLockSettings(current, v, vm, gen5w, backgroundOk) { update(it) }
    }

    if (showDevicePicker) {
        BluetoothDevicePicker(
            vm,
            onPick = { device ->
                // Choosing a device is what turns AutoLock ON for this car, not the toggle: the toggle cannot appear until this
                // is done (see above), so the pick IS the enable. Dry run is off (see AutoLockConfig): the car really locks.
                update(current.copy(deviceAddress = device.address, deviceName = device.name, enabled = true, dryRun = false))
                showDevicePicker = false
            },
            onDismiss = { showDevicePicker = false },
        )
    }
}

/**
 * The first-car setup. Four rows, in the order they have to happen, each showing its own state and
 * the one action that clears it. They are genuinely ordered -- there is no paired-device list to pick
 * from without the Bluetooth permission, and nothing reacts in the background without the exemption
 * -- so the later rows are disabled until the earlier ones are done rather than letting the user tap
 * something that cannot work yet.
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

        // Optional on purpose, and last: the watcher notification is a real feature (it is the only
        // sign AutoLock is running), so hiding it is the user's call, not a prerequisite. Hiding it
        // leaves the "your car was locked" notice alone -- different channel.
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
    // The slider drags locally and persists once, on settle: a DataStore write behind every frame of
    // a drag is a write per frame.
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

        // AutoLock's notification controls (its alerts, the watcher notification, and the
        // permission and reliability prompts it depends on) are in Settings -> Notifications, next
        // to every other reason an alert might or might not arrive.
        if (current.enabled) {
            StatusRow("Car Bluetooth device", current.deviceName ?: "Not set")
            MorphTextButton(
                "Change device",
                onClick = { showDevicePicker = true },
            )

            // The reliability prompts, in the order they matter. Both are what actually lets AutoLock
            // fire after you walk away -- a Doze-suspended process never reacts to the disconnect, and
            // a missing notification permission makes every step silent.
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

            // The two waits are separate, and the user only ever sees the SECOND one. That is why this
            // is spelled out: the confirmation happens first -- Android's own walk-away detection,
            // usually 10 to 15 seconds and up to 20 -- and the grace period below is ADDITIONAL time
            // on top of it. "Waits 15s" read as the whole delay when it was only half of it.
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

            // The shared StatusChip (Widgets.kt), not a one-off Surface: the Updates card elsewhere
            // in Settings had hand-rolled the same live-status pill with a different fill and
            // padding, and a detection state and an update state are the same kind of readout in
            // the same kind of card.
            val evalStates by vm.autoLockState.collectAsStateWithLifecycle()
            evalStates[v.vin]?.takeIf { it.detection != DetectionState.IDLE }?.let { s ->
                StatusChip(
                    text = "${s.detection.label()}" +
                        if (s.detection == DetectionState.GRACE) " · ${s.graceRemaining}s" else "",
                    tint = MaterialTheme.colorScheme.primary,
                )
                // The detection says what happened; this says WHY, in the place the user is already
                // standing. It is the one thing the old section never showed: a skip and a failure
                // both looked like nothing at all from here.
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
    // GlassAlertDialog (Ambient.kt), like every other dialog in the app. Nothing about picking a Bluetooth device needs its
    // own dialog treatment, and its dismiss action is a MorphTextButton like all the rest.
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
 * "Stay unlocked while you're beside it": AutoLock's one use of the phone's location. After a walk is detected, it reads where the
 * phone is, once, and holds the lock back while the phone is still beside the car (see WalkAwayGeometry). That read happens with the
 * app in the background, which on Android 10+ needs background location; this row asks for it, behind its own explanation first
 * (the prominent disclosure Google Play requires), and only when the person chooses to.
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
    // Whether this build asks for background location at all: the Play build holds it back until Play has approved its
    // declaration (app/src/play/AndroidManifest.xml), and a request for an undeclared permission is silently refused.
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

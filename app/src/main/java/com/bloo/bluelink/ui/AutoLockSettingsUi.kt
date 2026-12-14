package com.bloo.bluelink.ui

import android.annotation.SuppressLint

import com.bloo.uicommon.StatusChip
import com.bloo.uicommon.DsGroup
import com.bloo.uicommon.DsToggle
import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.SectionDivider

import com.bloo.uicommon.SettingsGroup


import com.bloo.uicommon.BodySmallText

import com.bloo.uicommon.StatusRow
import com.bloo.uicommon.ToggleRow

import com.bloo.bluelink.data.hasPermission
import android.Manifest
import android.app.NotificationManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Bluetooth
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.autolock.AutoLockConfig
import com.bloo.bluelink.autolock.AutoLockNotification
import com.bloo.bluelink.autolock.DetectionState
import com.bloo.bluelink.data.LiveCharge
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.autoLockConfig
import com.bloo.bluelink.data.isBackgroundUnrestricted
import com.bloo.bluelink.data.requestBackgroundUnrestricted
import com.bloo.bluelink.data.setAutoLockConfig
import com.bloo.uicommon.BlooSlider
import kotlin.math.roundToInt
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
        // The way out is always here: AutoLock switched on but not fully set up (a permission missing) showed only the setup steps,
        // with no switch to turn it off (#19). Off and never set up, it says so, rather than leaving the question open.
        SettingsGroup {
            if (current.enabled) {
                DsToggle(
                    "AutoLock for ${v.name}",
                    true,
                    description = "On, but not fully set up. Turn it off and it never locks ${v.name} by itself.",
                    onChange = { update(current.copy(enabled = it)) },
                )
            } else {
                StatusRow("AutoLock for ${v.name}", "Off")
                DsCaption("Off until you set it up below.")
            }
        }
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

/** The real controls, for every car once the first one has been set up. */
@Composable
@SuppressLint("InlinedApi") // The API-33 constant is only compared by hasPermission's own guard.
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

    DsGroup("AutoLock") {
        DsCaption(
            "Locks ${v.name} when you walk away, using the car's Bluetooth to tell you've left.",
        )
        DsToggle(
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
                DsCaption(
                    "Needed so it can lock after you walk away.",
                )
                MorphTextButton(
                    "Allow background activity",
                    onClick = { LiveCharge.requestBackgroundUnrestricted(context) },
                )
            } else if (!notificationsOk) {
                DsCaption(
                    "Without it, locking happens silently.",
                )
            }

            // Spelled out because the grace period is additional to Android's own walk-away confirmation (usually 10-20 s).
            DsCaption(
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
            DsCaption(
                if (graceNow == 0) {
                    "Locks right after that."
                } else {
                    "Then it waits ${graceNow}s more."
                },
            )
            if (gen5w) {
                DsCaption(
                    "Gen 5W head units are slow to lock, so most of the delay is theirs. Lower the grace period to lock sooner.",
                )
            }

            AutoLockBesideCarRow(v.name)

            DsToggle(
                "Wait for a walk",
                current.requireWalk,
                description = if (current.requireWalk) {
                    "On: locks only once your phone senses you walking away."
                } else {
                    "Off: locks when the car's Bluetooth disconnects, after the countdown."
                },
            ) { update(current.copy(requireWalk = it)) }

            DsToggle(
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
                s.lastOutcome?.let { DsCaption(it) }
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

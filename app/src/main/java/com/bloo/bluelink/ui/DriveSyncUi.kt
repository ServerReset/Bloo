package com.bloo.bluelink.ui

import com.bloo.uicommon.ConfirmCancelButtons
import com.bloo.uicommon.DsGroup

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton

import com.bloo.uicommon.SettingsGroup

import com.bloo.uicommon.BlooTextField

import com.bloo.uicommon.BodyMediumText


import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.bloo.bluelink.data.SyncMerge
import com.bloo.bluelink.data.relativeLabel
import com.bloo.bluelink.data.removeSyncedDevice
import com.bloo.bluelink.data.setPrimaryDevice
import com.bloo.bluelink.data.syncDeviceName
import com.bloo.bluelink.wear.WatchPresence
import com.bloo.bluelink.wear.WatchSignIn
import com.bloo.uicommon.ReorderableRows
import kotlinx.coroutines.delay
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Multi-device Drive sync UI: the device list/reorder section, per-device row, and the setup dialog. */

/**
 * The synced-devices registry in "Backup & sync": a drag-to-reorder list where the top device is the primary, the
 * source of truth others adopt.
 */
@Composable
internal fun SyncDevicesSection(state: UiState, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val devices by vm.syncDevices.collectAsStateWithLifecycle()
    if (devices.isEmpty()) return
    DsGroup(strings.syncedDevicesGroup) { SyncDevicesContent(state, vm) }
}

/**
 * The watch entry when Drive sync is off: the device list (which carries "Set up watch") only exists with sync on, so without
 * this a phone that skipped sync had no way back to the watch setup after onboarding (issue #11).
 */
@Composable
internal fun WatchSetupEntry() {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val liveWatch by WatchPresence.watch.collectAsStateWithLifecycle()
    val signInState by WatchSignIn.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { WatchPresence.refresh(context) }
    val signedIn = remember(liveWatch, signInState) { liveWatch?.let { WatchSignIn.isSignedIn(context, it.id) } ?: false }
    var showSetupWatch by remember { mutableStateOf(false) }
    val watch = liveWatch
    when {
        watch == null -> DsButton(strings.setupWatchTitle, onClick = { showSetupWatch = true }, icon = Icons.Filled.Watch)
        !signedIn -> DsButton(strings.signWatchInTpl.replace("%1\$s", watch.name.ifBlank { strings.watchNameFallback }), onClick = { WatchSignIn.offer(context) }, icon = Icons.Filled.Watch)
        else -> DsText(strings.watchSignedInTpl.replace("%1\$s", watch.name.ifBlank { strings.yourWatch }), role = DsTextRole.Caption)
    }
    WatchSignInDialog()
    if (showSetupWatch) SetupWatchDialog(phoneName = strings.thisPhone, onDismiss = { showSetupWatch = false })
}

/**
 * The inside of the "Synced devices" box: a hint, every phone (drag the top one to make it primary)
 * with its watch tucked underneath, and a warning when a device has gone quiet.
 */
@Composable
private fun SyncDevicesContent(state: UiState, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val devices by vm.syncDevices.collectAsStateWithLifecycle()
    val identity by vm.syncIdentity.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf(false) }

    // The one order every device shows: primary on top, then the shared file's order (see SyncMerge.orderDevices), not
    // last seen, which differs per phone.
    val ordered = remember(devices, identity.primaryId) { SyncMerge.orderDevices(devices, identity.primaryId) }

    val primaryName = ordered.firstOrNull { it.id == identity.primaryId }?.name?.ifBlank { null }
    val phones = remember(ordered) { ordered.filter { !it.isWatch } }
    val registryWatches = remember(ordered) { ordered.filter { it.isWatch } }
    // Two lines: a status readout, then the instruction, so the status does not read as a command.
    DsText(
        role = DsTextRole.Caption,
        text = buildString {
            append((if (phones.size == 1) strings.phonesCountOne else strings.phonesCountMany).replace("%1\$s", phones.size.toString()))
            primaryName?.let { append(strings.isPrimaryTpl.replace("%1\$s", it)) }
        },
    )
    val context = LocalContext.current
    val liveWatch by WatchPresence.watch.collectAsStateWithLifecycle()
    val signInState by WatchSignIn.state.collectAsStateWithLifecycle()
    // Only while on screen: a backgrounded Settings keeps its composition, and the poll would keep asking the watch.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                WatchPresence.refresh(context)
                delay(WATCH_REFRESH_MS)
            }
        }
    }
    var showSetupWatch by remember { mutableStateOf(false) }
    // The one device or watch the wearer is being asked to remove (the dialog below says what that does).
    var removal by remember { mutableStateOf<Removal?>(null) }
    // Read again when the sign-in moves on, so the sign-in button goes away the moment the watch acknowledges it.
    val signedIn = remember(liveWatch, signInState) { liveWatch?.let { WatchSignIn.isSignedIn(context, it.id) } ?: false }

    ReorderableRows(
        items = phones,
        keyOf = { it.id },
        // The new top device becomes primary; setPrimaryDevice persists and syncs so every device converges.
        onReorder = { reordered -> reordered.firstOrNull()?.let { vm.setPrimaryDevice(it.id) } },
        spacing = GapRow,
    ) { device, itemDragHandle, dragging ->
        // A Column: a reorderable row slot stacks its children on top of each other. spacedBy(GapRow), as every row stack.
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow)) {
            val isSelf = device.id == identity.deviceId
            // This phone's watches per the registry (a watch written before it had a phone sits under the primary). The live watch
            // is drawn from the connection below, not twice.
            val attached = registryWatches.filter { w ->
                (w.hostId.ifBlank { identity.primaryId }) == device.id && !(isSelf && isConnectedWatch(liveWatch, w))
            }
            SyncDeviceRow(
                device = device,
                isSelf = isSelf,
                isPrimary = device.id == identity.primaryId,
                dragging = dragging,
                modifier = itemDragHandle,
                onRename = { renaming = true },
                onRemove = { removal = Removal(device.id, device.name, watch = false) },
            )
            // Drawn in the same item slot, after the phone row -- not reorderable items themselves.
            val live = liveWatch.takeIf { isSelf }
            val registered = attached
            live?.let { watch ->
                WearCompanionRow(
                    name = watch.name,
                    detail = if (signedIn) strings.watchSignedInDetail else strings.watchConnectedDetail,
                    modifier = Modifier.padding(start = CompanionIndent),
                    onRemove = null,
                    // Only while there is something to do: a watch that is already signed in has no sign-in button.
                    action = if (signedIn) null else {
                        {
                            DsButton(
                                strings.signWatchInButton,
                                onClick = { WatchSignIn.offer(context) },
                                icon = Icons.Filled.Watch,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DsText(strings.signWatchInCaption, role = DsTextRole.Caption)
                        }
                    },
                )
            }
            registered.forEach { watch ->
                WearCompanionRow(
                    name = watch.name,
                    detail = listOf(watch.model, relativeLabel(watch.lastSeenMs))
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    modifier = Modifier.padding(start = CompanionIndent),
                    onRemove = { removal = Removal(watch.id, watch.name, watch = true) },
                )
            }
            if (isSelf && live == null && registered.isEmpty()) {
                // Under this phone on purpose: setting a watch up connects it to the device you are holding.
                CompanionActionRow(
                    label = strings.setupWatchTitle,
                    caption = strings.connectsToTpl.replace("%1\$s", device.name.ifBlank { strings.thisPhone }),
                    modifier = Modifier.padding(start = CompanionIndent),
                    onClick = { showSetupWatch = true },
                )
            }
        }
    }
    WatchSignInDialog()
    removal?.let { r ->
        GlassAlertDialog(
            onDismissRequest = { removal = null },
            icon = if (r.watch) Icons.Filled.Watch else Icons.Filled.Smartphone,
            title = strings.removeDeviceTpl.replace("%1\$s", r.name.ifBlank { if (r.watch) strings.thisWatch else strings.thisPhone }),
            text = {
                BodyMediumText(
                    strings.removedEverywhere,
                )
            },
            buttons = {
                ConfirmCancelButtons(
                    strings.removeButton,
                    onConfirm = { vm.removeSyncedDevice(r.id); removal = null },
                    onCancel = { removal = null },
                    confirmEmphasis = ButtonEmphasis.Deny,
                    cancel = strings.keepButton,
                )
            },
        )
    }
    if (showSetupWatch) {
        SetupWatchDialog(
            phoneName = phones.firstOrNull { it.id == identity.deviceId }?.name?.ifBlank { null } ?: strings.thisPhone,
            onDismiss = { showSetupWatch = false },
        )
    }

    if (renaming) {
        var draft by remember { mutableStateOf(identity.deviceName) }
        val scheme = MaterialTheme.colorScheme
        // Stacked full-width buttons.
        GlassAlertDialog(
            onDismissRequest = { renaming = false },
            icon = Icons.Filled.Smartphone,
            title = strings.renameDeviceTitle,
            text = {
                BodyMediumText(strings.renameDeviceBody, color = scheme.onSurfaceVariant)
                // "Name this device" is an ordinary form field, not a credential.
                BlooTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { DsText(strings.deviceNameLabel) },
                    placeholder = { DsText(Build.MODEL ?: strings.thisDevice) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            buttons = {
                ConfirmCancelButtons(
                    strings.save,
                    onConfirm = {
                        if (draft.isNotBlank()) vm.renameThisDevice(draft)
                        renaming = false
                    },
                    onCancel = { renaming = false },
                    enabled = draft.isNotBlank(),
                    cancel = strings.cancel,
                )
            },
        )
    }
}

/** A device or watch the wearer has asked to remove, until they confirm or keep it. */
private data class Removal(val id: String, val name: String, val watch: Boolean)

/** How far a companion is inset under its phone row. */
private val CompanionIndent = 14.dp

private const val WATCH_REFRESH_MS = 6_000L

/** Whether a registry watch entry is the watch this phone is connected to right now. */
private fun isConnectedWatch(connected: WatchPresence.ConnectedWatch?, entry: SyncMerge.SyncDevice): Boolean =
    connected != null && entry.id == "watch:${connected.id}"

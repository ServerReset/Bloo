package com.bloo.bluelink.ui

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsNumber



import com.bloo.uicommon.innerGlassPanel

import com.bloo.uicommon.StandardShape


import com.bloo.uicommon.ButtonIcon
import com.bloo.uicommon.Dot
import com.bloo.uicommon.MorphIconButton
import androidx.compose.material.icons.filled.Delete
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.SyncMerge
import com.bloo.uicommon.PrimaryTextStyle
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.ButtonIconSize
import androidx.compose.foundation.layout.Arrangement
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.STALE_DEVICE_MS
import com.bloo.bluelink.data.relativeLabel
import com.bloo.uicommon.SecondaryTextStyle

private const val ACTIVE_DEVICE_MS = 10L * 60 * 1000

/** How recently a device checked in: drives the dot beside its name and the wording under it. */
private enum class DeviceHealth { ACTIVE, RECENT, STALE, UNKNOWN }

private fun healthOf(lastSeenMs: Long, isSelf: Boolean, now: Long): DeviceHealth = when {
    isSelf -> DeviceHealth.ACTIVE
    lastSeenMs <= 0 -> DeviceHealth.UNKNOWN
    now - lastSeenMs <= ACTIVE_DEVICE_MS -> DeviceHealth.ACTIVE
    now - lastSeenMs > STALE_DEVICE_MS -> DeviceHealth.STALE
    else -> DeviceHealth.RECENT
}

/**
 * One phone in the drag-to-reorder devices list, in an outlined box of its own: drag handle, a star
 * for the primary, the name with "This device" / "Primary" tags, a health dot with the model and
 * last-seen line, and rename (this device) or remove (any other; the remove dialog is in DriveSyncUi).
 */
@Composable
internal fun SyncDeviceRow(
    device: SyncMerge.SyncDevice,
    isSelf: Boolean,
    isPrimary: Boolean,
    dragging: Boolean,
    modifier: Modifier,
    onRename: () -> Unit,
    /**
     * Never offered for [isSelf]: removal is a courtesy prune of a stale peer, not a way to leave
     * sync.
     */
    onRemove: () -> Unit,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val scheme = MaterialTheme.colorScheme
    val shape = StandardShape
    val health = healthOf(device.lastSeenMs, isSelf, System.currentTimeMillis())
    Row(
        Modifier.fillMaxWidth().then(
                if (dragging) {
                    Modifier.themedDropShadow(shape)
                } else {
                    Modifier
                },
            )
            // The app's one inner-glass panel (SettingsPrimitives), not per-row outlines that read as boxes in a box.
            .innerGlassPanel(GapSection)
            ,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.bloo.uicommon.BlooIcon(Icons.Filled.DragHandle, modifier = modifier, size = com.bloo.uicommon.IconSize.Row, tint = scheme.onSurfaceVariant.copy(alpha = com.bloo.uicommon.BlooAlpha.MutedIcon), description = strings.dragToReorderDesc)
        Spacer(Modifier.width(GapGroup))
        // One icon per row: the device itself. The star was a second signal for what the chip says.
        com.bloo.uicommon.BlooIcon(Icons.Filled.Smartphone, size = com.bloo.uicommon.IconSize.Feature, tint = if (isPrimary) scheme.primary else scheme.onSurfaceVariant)
        Spacer(Modifier.width(GapGroup))
        Column(Modifier.weight(1f)) {
            // The name takes the full width; the tags sit on their own line under it, so a narrow screen never pushes them off the edge.
            DsText(
                device.name.ifBlank { strings.unnamedDevice },
                role = DsTextRole.Body,
                weight = if (isPrimary || isSelf) FontWeight.SemiBold else FontWeight.Normal,
                // A long device name wraps to a second line rather than being cut off with an ellipsis.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (isSelf || isPrimary) {
                Row(horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                    if (isSelf) DeviceTag(strings.thisDevice, scheme.primary)
                    if (isPrimary) DeviceTag(strings.primaryTag, scheme.tertiary)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val dot = when (health) {
                    DeviceHealth.ACTIVE -> scheme.primary
                    DeviceHealth.RECENT -> scheme.outline
                    DeviceHealth.STALE -> scheme.error
                    DeviceHealth.UNKNOWN -> scheme.outlineVariant
                }
                Dot(dot, 7.dp)
                Spacer(Modifier.width(GapRow))
                val seen = when {
                    isSelf || health == DeviceHealth.ACTIVE -> strings.activeNow
                    else -> relativeLabel(device.lastSeenMs).ifBlank { strings.neverSyncedDevice }
                }
                // Two short lines, each allowed to wrap: what it is, then when it was last seen and its version.
                val model = device.model.takeIf { it.isNotBlank() && !it.equals(device.name, ignoreCase = true) }
                val status = listOfNotNull(seen, device.appVersion.takeIf { it.isNotBlank() }?.let { "v$it" }).joinToString(" · ")
                Column {
                    model?.let { DsText(it, role = DsTextRole.Secondary, color = scheme.onSurfaceVariant) }
                    DsNumber(
                        status,
                        style = SecondaryTextStyle(),
                        weight = FontWeight.Medium,
                        maxLines = 2,
                        color = if (health == DeviceHealth.STALE) scheme.error else scheme.onSurfaceVariant,
                    )
                }
            }
            if (health == DeviceHealth.STALE) {
                DsText(
                    strings.staleSyncCaption,
                    role = DsTextRole.Secondary,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        if (isSelf) {
            MorphIconButton(onClick = onRename, description = strings.renameDeviceTitle) {
                ButtonIcon(Icons.Filled.Edit, strings.renameDeviceTitle)
            }
        } else {
            RemoveDeviceButton(device.name, strings.thisDeviceLower, onRemove)
        }
    }
}

@Composable
internal fun DeviceTag(text: String, color: Color) {
    DsText(text, modifier = Modifier.padding(start = GapRow), role = DsTextRole.Secondary, color = color, maxLines = 1)
}

/**
 * The remove button on a synced-device row. It only asks: the confirm dialog in DriveSyncUi says what removing does, so the
 * button itself is a plain action, not a tap-twice trap.
 */
@Composable
internal fun RemoveDeviceButton(name: String, fallbackNoun: String, onRemove: () -> Unit) {
    val who = name.ifBlank { fallbackNoun }
    val description = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.removeFromSyncedTpl.replace("%1\$s", who)
    MorphIconButton(onClick = onRemove, description = description) {
        com.bloo.uicommon.BlooIcon(Icons.Filled.Delete, size = ButtonIconSize, tint = MaterialTheme.colorScheme.onSurfaceVariant, description = description)
    }
}

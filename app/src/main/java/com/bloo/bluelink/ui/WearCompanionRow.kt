package com.bloo.bluelink.ui

import com.bloo.uicommon.DialogButton
import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.ListButton

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton
import com.bloo.uicommon.DsButtonTone

import com.bloo.uicommon.BodySmallText





import com.bloo.uicommon.PanelTone
import com.bloo.uicommon.Notice
import com.bloo.uicommon.innerGlassPanel


import com.bloo.uicommon.BodyMediumText

import com.bloo.uicommon.IconBadge
import com.bloo.uicommon.PrimaryText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.SecondaryTextStyle

/**
 * The watch, as one card under the phone it belongs to: its glyph, its name and status (PRIMARY and SECONDARY text), a remove
 * button for a watch Bloo knows but is not connected to, and [action] under them when there is something to do (signing it in).
 * Deliberately not a [SyncDeviceRow]: a watch has no drag handle and no star, because it depends on its phone. [onRemove] is null
 * for a live Data Layer watch -- pairing is managed by Wear OS, not by Bloo.
 */
@Composable
fun WearCompanionRow(
    name: String,
    detail: String,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)?,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .innerGlassPanel(GapGroup),
        verticalArrangement = Arrangement.spacedBy(GapRow),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon = Icons.Filled.Watch, tint = MaterialTheme.colorScheme.primary, badge = com.bloo.uicommon.BadgeSize.Medium)
            Spacer(Modifier.width(GapGroup))
            Column(Modifier.weight(1f)) {
                PrimaryText(name.ifBlank { "Watch" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (detail.isNotBlank()) DsCaption(detail)
            }
            if (onRemove != null) RemoveDeviceButton(name, "this watch", onRemove)
        }
        action?.invoke()
    }
}

/**
 * An action hanging off a device row in the sync list: the standard button with a one-line caption
 * under it, indented to sit under the device it belongs to. "Set up watch" and "Sign watch in" are
 * both this.
 */
@Composable
fun CompanionActionRow(label: String, caption: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // No leading arrow, matching WearCompanionRow: the indent carries the relationship, and the
        // button already wears the watch glyph.
        Column(Modifier.weight(1f)) {
            DsButton(label, onClick = onClick, icon = Icons.Filled.Watch)
            DsText(caption, role = DsTextRole.Caption)
        }
    }
}

/**
 * Two tappable choice cards instead of three same-weight text buttons, so "start fresh" vs. "join
 * an existing sync" reads as an actual decision rather than an arbitrary button order.
 */
@Composable
internal fun DriveSyncSetupDialog(
    onDismissRequest: () -> Unit,
    onSaveToDrive: () -> Unit,
    onOpenFromDrive: () -> Unit,
    // True when this device has synced before / knows about other devices.
    hasExistingSync: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    // Local warning step: first tap of "Save to Drive" while already synced flips this on and swaps
    // the row for a warning + explicit "Create anyway"; the recommended action is to join the
    // existing file instead.
    var warnNewFile by remember { mutableStateOf(false) }
    GlassAlertDialog(
        onDismissRequest = onDismissRequest,
        icon = Icons.Filled.Cloud,
        title = strings.driveTitle,
        text = {
            BodyMediumText(strings.driveBody, color = scheme.onSurfaceVariant)
            // Join first - it's the correct choice when another device already set sync up, and
            // making it the emphasized (active) card steers people away from accidentally creating
            // a second file.
            DriveSyncChoiceRow(
                icon = Icons.Filled.FileOpen, title = strings.driveOpenTitle,
                subtitle = strings.driveOpenSubtitle, emphasized = hasExistingSync,
                onClick = onOpenFromDrive,
            )
            if (warnNewFile) {
                // The one risky step, said plainly, with the safe choice one tap away.
                Notice(strings.driveWarnText, PanelTone.Alert) {
                    DsButton(
                        label = strings.driveStartNew, onClick = onSaveToDrive,
                        modifier = Modifier.fillMaxWidth(), tone = DsButtonTone.Deny,
                    )
                }
            } else {
                DriveSyncChoiceRow(
                    icon = Icons.Filled.CreateNewFolder,
                    title = if (hasExistingSync) strings.driveStartNew else strings.driveSaveToDrive,
                    subtitle = if (hasExistingSync) strings.driveReplaces else strings.driveStartFresh,
                    onClick = { if (hasExistingSync) warnNewFile = true else onSaveToDrive() },
                )
            }
        },
        buttons = { DialogButton(strings.cancel, onDismissRequest) },
    )
}

@Composable
internal fun DriveSyncChoiceRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    // Highlights this choice as the recommended one (filled/active MorphButton).
    emphasized: Boolean = false,
) {
    // The app's one list button, like every other pick-one list.
    ListButton(title = title, onClick = onClick, subtitle = subtitle, icon = icon, active = emphasized)
}

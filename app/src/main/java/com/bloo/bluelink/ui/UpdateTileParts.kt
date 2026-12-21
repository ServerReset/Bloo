package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState


import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsActionList





import com.bloo.uicommon.announcesChanges

import com.bloo.uicommon.AnimatedSwap

import com.bloo.uicommon.PopVisible

/**
 * Update surfaces: [UpdateAvailableTile], the standalone update tile pinned below the hero tile, and
 * [UpdateStatusLine], the shared live-status row used by the tile and [SettingsHeroCard]'s expanded body.
 */

import com.bloo.uicommon.UiAction
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.uicommon.lowPowerSoft
import com.bloo.uicommon.IconBadgeContainer
import com.bloo.uicommon.ProgressBar
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.ButtonEmphasis
import androidx.compose.ui.graphics.Color





@Composable
internal fun UpdateDismissRow(state: UiState, vm: AppViewModel, modifier: Modifier = Modifier) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val updateNow by vm.updateProgress.collectAsStateWithLifecycle()
    val busy = updateNow.downloading || updateNow.installing
    DsActionList(
        actions = listOf(
            UiAction(strings.remindMe, emphasis = ButtonEmphasis.Confirm, enabled = !busy) { vm.snoozeUpdate() },
            UiAction(strings.notNow, emphasis = ButtonEmphasis.Deny, enabled = !busy, onClick = vm::dismissUpdate),
        ),
        modifier = modifier,
    )
}



/**
 * The live status half of the update flow: the tonal icon badge, the animated one-line status
 * ("Downloading", "Downloaded · tap Install", "Installing silently via Shizuku…") and the download
 * progress bar.
 */
@Composable
internal fun UpdateStatusLine(
    deltaLabel: String,
    seamless: Boolean,
    state: UiState,
    vm: AppViewModel,
    /**
     * False when the tile's own summary is already [deltaLabel], which happens whenever the release
     * has no display title -- the summary is `displayTitle ?: deltaLabel`.
     */
    showDelta: Boolean = true,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val scheme = MaterialTheme.colorScheme
    val downloadProgress by vm.updateDownloadProgress.collectAsStateWithLifecycle()
    // ONE state-driven status line: statusKind, not the rendered string, drives the AnimatedContent, so the static
    // word stays put while the percent moves.
    val (statusIcon, statusKind, statusTint) = when {
        state.updateInstalling -> Triple(Icons.Filled.SystemUpdate, "installing", scheme.onSurfaceVariant)
        state.updateDownloading -> Triple(Icons.Filled.Download, "downloading", scheme.onSurfaceVariant)
        state.updateApkReady && seamless -> Triple(AppIcons.CheckCircle, "ready_seamless", Color(com.bloo.bluelink.data.BlooColors.chargeGreen))
        state.updateApkReady -> Triple(AppIcons.CheckCircle, "ready", Color(com.bloo.bluelink.data.BlooColors.chargeGreen))
        seamless -> Triple(AppIcons.Bolt, "seamless", scheme.onSurfaceVariant)
        else -> Triple(Icons.Filled.SystemUpdate, "update", scheme.primary)
    }
    // Sprung, not snapped: the tint (neutral -> ChargeGreen once ready) carries the progress, like the charge bar's fill.
    val animatedStatusTint by androidx.compose.animation.animateColorAsState(
        targetValue = statusTint,
        animationSpec = lowPowerSoft(Spring.StiffnessLow),
        label = "updateStatusTint",
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GapRow)) {
        // A tonal badge behind the icon, not a bare glyph -- the same "icon gets its own coloured
        // circle" weight every pebble's stat hero leads with.
        IconBadgeContainer(containerColor = animatedStatusTint.copy(alpha = com.bloo.uicommon.BlooAlpha.BadgeFill), size = com.bloo.uicommon.BadgeSize.Medium.disc) {
            AnimatedContent(
                targetState = statusIcon,
                transitionSpec = { (fadeIn() + scaleIn(initialScale = com.bloo.uicommon.MotionBadgePopScale)) togetherWith (fadeOut() + scaleOut(targetScale = com.bloo.uicommon.MotionBadgePopScale)) },
                label = "updateStatusIcon",
            ) { icon ->
                com.bloo.uicommon.BlooIcon(icon, size = com.bloo.uicommon.IconSize.Row, tint = animatedStatusTint)
            }
        }
        AnimatedSwap(statusKind, label = "updateStatusText", modifier = Modifier.weight(1f).announcesChanges()) { kind ->
            val textStyle = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                color = LocalContentColor.current,
            )
            // The runtime style goes through LocalTextStyle, which the Plain role inherits.
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides textStyle) {
                when (kind) {
                    "installing" -> DsText(strings.statusInstallingShizuku, role = DsTextRole.Plain)
                    "downloading" -> DsText(strings.statusDownloading, role = DsTextRole.Plain)
                    "ready_seamless" -> DsText(strings.statusDownloadedShizuku, role = DsTextRole.Plain)
                    "ready" -> DsText(strings.statusDownloadedTapInstall, role = DsTextRole.Plain)
                    "seamless" -> DsText(strings.statusSeamless, role = DsTextRole.Plain)
                    // Never blank: with showDelta false an empty line left the icon badge floating alone in the row.
                    else -> DsText(if (showDelta) deltaLabel else strings.statusReadyToDownload, role = DsTextRole.Plain)
                }
            }
        }
    }
    // Live download progress bar. See PopVisible's own doc.
    PopVisible(visible = state.updateDownloading) {
        // fillMaxWidth() is required: a Row directly inside AnimatedVisibility that sizes a weighted child collapses to
        // near-zero width without it.
        Column(Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(GapRow))
            ProgressBar(downloadProgress)
        }
    }
}

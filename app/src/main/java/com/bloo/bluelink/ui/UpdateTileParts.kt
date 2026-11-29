package com.bloo.bluelink.ui

/**
 * Update surfaces split out of Hero.kt: [UpdateAvailableTile], the standalone update tile pinned
 * below the hero tile, and [UpdateStatusLine], the shared live-status row used by the tile and
 * [SettingsHeroCard]'s expanded body.
 */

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.update.UpdateInfo
import com.bloo.bluelink.data.NoteSection
import com.bloo.bluelink.data.ReleaseNotes
import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import com.bloo.uicommon.lowPowerSoft
import com.bloo.uicommon.IconBadgeContainer
import com.bloo.uicommon.ProgressBar
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.SecondaryTextStyle
import com.bloo.uicommon.content
import com.bloo.uicommon.StatusCard

/**
 * A full-width glass panel nested inside an already-elevated card: `shadow = false` so it does not
 * draw a second drop shadow inside the card (see glassEdge's own doc). Shared by every nested panel
 * on the update surfaces.
 */
@Composable
internal fun NestedGlassPanel(hazeState: dev.chrisbanes.haze.HazeState?, content: @Composable () -> Unit) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(), shape = SmallShape, hazeState = hazeState, shadow = false,
        content = content,
    )
}

/**
 * What this update changes, in sections (see [ReleaseNotes]): each area of the app the build touched under its own heading, its changes
 * as a list. A long section shows its first few, with the rest a tap away. The release page's install guide is not shown here: the card
 * itself is how this copy updates.
 */
@Composable
internal fun UpdateReleaseNotes(info: UpdateInfo, hazeState: dev.chrisbanes.haze.HazeState? = null, flat: Boolean = false) {
    val sections = remember(info.run.releaseNotes) { ReleaseNotes.sections(info.run.releaseNotes) }
    if (sections.isEmpty()) return
    NotesBlock(flat, hazeState) {
        Column(Modifier.padding(GapGroup), verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            RevealText("What's new", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            sections.forEach { NoteSectionBlock(it) }
        }
    }
}

/** How many of a section's changes show before "Show N more". */
private const val NotesShownPerSection = 4

@Composable
private fun NoteSectionBlock(section: NoteSection) {
    var showAll by rememberSaveable(section.title) { mutableStateOf(false) }
    val shown = if (showAll) section.items else section.items.take(NotesShownPerSection)
    val hidden = section.items.size - shown.size
    Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(GapRow / 2)) {
        RevealText(section.title, style = SecondaryTextStyle(), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        shown.forEach { item ->
            Row(horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                RevealText("•", style = SecondaryTextStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                RevealText(item, style = SecondaryTextStyle(), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            }
        }
        if (hidden > 0 || showAll && section.items.size > NotesShownPerSection) {
            MorphTextButton(
                if (showAll) "Show less" else "Show $hidden more",
                onClick = { showAll = !showAll },
                emphasis = ButtonEmphasis.Tonal,
            )
        }
    }
}

/** A block of notes: its own glass panel, or, inside an update card, just its content (one surface for the whole card). */
@Composable
private fun NotesBlock(flat: Boolean, hazeState: dev.chrisbanes.haze.HazeState?, content: @Composable () -> Unit) {
    if (flat) content() else NestedGlassPanel(hazeState, content)
}

@Composable
internal fun UpdateDismissRow(state: UiState, vm: AppViewModel, modifier: Modifier = Modifier) {
    val busy = state.updateDownloading || state.updateInstalling
    ActionRow(modifier) {
        MorphTextButton(
            "Remind me",
            onClick = { vm.snoozeUpdate() },
            enabled = !busy,
            emphasis = ButtonEmphasis.Confirm,
        )
        MorphTextButton("Not now", onClick = vm::dismissUpdate, enabled = !busy, emphasis = ButtonEmphasis.Deny)
    }
}

/** The update surfaces' one status card, the same on both tracks: the shared [StatusCard] on the app's glass panel. */
@Composable
internal fun UpdateStatusCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String?,
    hazeState: dev.chrisbanes.haze.HazeState?,
) {
    StatusCard(icon, tint, title, subtitle, panel = { content -> NestedGlassPanel(hazeState, content) })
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
    val scheme = MaterialTheme.colorScheme
    val downloadProgress by vm.updateDownloadProgress.collectAsStateWithLifecycle()
    // ONE state-driven status line -- see the tile's own long comment (git history) on why
    // statusKind, not the rendered string, drives the AnimatedContent: the static word must stay
    // put while the percent moves.
    val (statusIcon, statusKind, statusTint) = when {
        state.updateInstalling -> Triple(Icons.Filled.SystemUpdate, "installing", scheme.onSurfaceVariant)
        state.updateDownloading -> Triple(Icons.Filled.Download, "downloading", scheme.onSurfaceVariant)
        state.updateApkReady && seamless -> Triple(AppIcons.CheckCircle, "ready_seamless", ChargeGreen)
        state.updateApkReady -> Triple(AppIcons.CheckCircle, "ready", ChargeGreen)
        seamless -> Triple(AppIcons.Bolt, "seamless", scheme.onSurfaceVariant)
        else -> Triple(Icons.Filled.SystemUpdate, "update", scheme.primary)
    }
    // Sprung, not a snap -- the tint is what carries "this got a step further along" (neutral ->
    // ChargeGreen once the APK is ready), so it gets the same treatment the charge bar's own
    // fill-colour spring does rather than cutting on one frame.
    val animatedStatusTint by androidx.compose.animation.animateColorAsState(
        targetValue = statusTint,
        animationSpec = lowPowerSoft(Spring.StiffnessLow),
        label = "updateStatusTint",
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GapRow)) {
        // A tonal badge behind the icon, not a bare glyph -- the same "icon gets its own coloured
        // circle" weight every pebble's stat hero leads with.
        IconBadgeContainer(containerColor = animatedStatusTint.copy(alpha = 0.15f), size = 36.dp) {
            AnimatedContent(
                targetState = statusIcon,
                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.6f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.6f)) },
                label = "updateStatusIcon",
            ) { icon ->
                Icon(icon, contentDescription = null, tint = animatedStatusTint, modifier = Modifier.size(20.dp))
            }
        }
        AnimatedSwap(statusKind, label = "updateStatusText", modifier = Modifier.weight(1f).announcesChanges()) { kind ->
            val textStyle = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                color = LocalContentColor.current,
            )
            when (kind) {
                "installing" -> RevealText("Installing silently via Shizuku…", style = textStyle)
                "downloading" -> RevealText("Downloading", style = textStyle)
                "ready_seamless" -> RevealText("Downloaded · installs silently via Shizuku", style = textStyle)
                "ready" -> RevealText("Downloaded · tap Install", style = textStyle)
                "seamless" -> RevealText("Installs silently via Shizuku, no prompts", style = textStyle)
                // Never blank: when showDelta is false the caller's own summary line already says
                // the delta, but leaving this Unit left the icon badge floating in the row with
                // nothing beside it -- a real empty gap, not just an unused word.
                else -> RevealText(if (showDelta) deltaLabel else "Ready to download", style = textStyle)
            }
        }
    }
    // Live download progress bar. See PopVisible's own doc.
    PopVisible(visible = state.updateDownloading, sizeAnimated = true) {
        // fillMaxWidth() is required here, not optional: a Row that's a DIRECT child of PopVisible
        // (AnimatedVisibility) and relies on weight() to size a child (the progress bar below)
        // collapses to a near-zero width without it -- AnimatedVisibility measures its content's
        // "natural" size before it has anything but the weighted child to size against, unlike a
        // Row inside an already-bounded parent.
        Column(Modifier.fillMaxWidth()) {
            Spacer(Modifier.height(GapRow))
            ProgressBar(downloadProgress)
        }
    }
}

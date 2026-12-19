package com.bloo.bluelink.ui

import com.bloo.uicommon.UpdateStatusCard
import com.bloo.uicommon.UpdateReleaseNotes
import com.bloo.uicommon.NestedGlassPanel
import com.bloo.uicommon.DsActionList

import com.bloo.uicommon.DsToggle
import com.bloo.uicommon.DsCaption

import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.UpdateInfo

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton




import com.bloo.uicommon.BodySmallText
import com.bloo.uicommon.RevealMutedText

import com.bloo.uicommon.expandEnterSized
import com.bloo.uicommon.expandExitSized
import com.bloo.uicommon.EnterOnce
import com.bloo.uicommon.expandContentTransform
import com.bloo.uicommon.PopVisible

import com.bloo.uicommon.ToggleRow

import com.bloo.uicommon.UiAction
import com.bloo.uicommon.ActionButtons
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.UpdateApi
import com.bloo.bluelink.data.buildLabel
import com.bloo.bluelink.update.PlayUpdates
import com.bloo.bluelink.update.UpdateRuntime
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.MorphButton
import com.bloo.uicommon.MorphButtonLabel
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.SecondaryTextStyle
import com.bloo.uicommon.confirmTone
import com.bloo.uicommon.container
import com.bloo.uicommon.content
import dev.chrisbanes.haze.HazeState

/**
 * The Activity around this context, so a Play flow can be started from a composable. Null for anything that is not one.
 */
internal tailrec fun Context.hostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.hostActivity()
    else -> null
}

/**
 * Whether an update is waiting, on whichever track this copy follows: the GitHub build the checker found and was not dismissed, or the
 * newer build Play reports. The update pebble, its section gate and the Settings card all read this, so they appear and go away together.
 */
internal fun UiState.updateOffered(): Boolean = (updateAvailable != null && !updateTileDismissed) || playUpdateAvailable

/**
 * The one update body, shown by the update pebble and the Settings card. What it offers depends on the track this copy follows
 * ([UpdateRuntime.usesGitHub]); the layout does not, so the two surfaces cannot drift apart.
 *
 * [primaryInBody] is false on the pebble, whose header already carries the primary action, so it is not offered twice.
 */
@Composable
internal fun UpdatePanel(
    state: UiState,
    vm: AppViewModel,
    hazeState: HazeState? = null,
    primaryInBody: Boolean = true,
    /** The version jump at the top of the body. The tile shows it here; Settings already shows it in its own header. */
    showHeadline: Boolean = false,
) {
    // One column for the whole body, so the sections are spaced the same way whichever track is shown.
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        if (UpdateRuntime.usesGitHub(LocalContext.current)) {
            GitHubUpdateBody(state, vm, hazeState, primaryInBody, showHeadline)
        } else {
            PlayUpdateBody(hazeState, primaryInBody)
        }
    }
}

@Composable
private fun GitHubUpdateBody(state: UiState, vm: AppViewModel, hazeState: HazeState?, primaryInBody: Boolean, showHeadline: Boolean) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val seamless = LocalAppearance.current.seamlessInstallShizuku && state.shizukuAvailable
    val info = state.updateAvailable?.takeIf { !state.updateTileDismissed }
    val current = vm.currentBuildNumber
    // Keyed on the build, so a new one opens with its details closed.
    var showDetails by rememberSaveable(info?.run?.runNumber) { mutableStateOf(false) }

    // The version jump, on the tile only (Settings shows it in its header). It sits above the card, as its headline.
    if (info != null && showHeadline) EnterOnce(expandFrom = Alignment.Top) { UpdateDeltaHero(current, info.run.runNumber) }

    // One card holds the whole update (status, action, dismiss, details): one glass surface, one size animation.
    // With no update waiting only the details disclosure shows, bare on the card (a panel round one button read empty).
    val body: @Composable () -> Unit = {
        Column(Modifier.then(if (info != null) Modifier.padding(GapGroup) else Modifier), verticalArrangement = Arrangement.spacedBy(GapRow)) {
            if (info != null) {
                val newLabel = buildLabel(info.run.runNumber)
                // Build delta ("build 812 → build 828") when the installed build is known, else just the target.
                val deltaLabel = if (current > 0) "${buildLabel(current)} → $newLabel" else newLabel
                // The version is already above, so the status line says what is happening, not the version again.
                UpdateStatusLine(deltaLabel, seamless, state, vm, showDelta = false)
                if (primaryInBody) {
                    val act = updateAction(state, info, seamless)
                    MorphButton(
                        onClick = { runUpdateAction(state, vm, info, context, strings) },
                        modifier = Modifier.fillMaxWidth(),
                        active = act.ready,
                        activeContainerColor = confirmTone().container,
                        activeContentColor = confirmTone().content,
                        enabled = !state.updateInstalling && !state.updateDownloading,
                        expressive = true,
                    ) {
                        MorphButtonLabel(act.icon, act.label, pending = false)
                    }
                }
                UpdateDismissRow(state, vm)
            }
            // Everything secondary sits behind this one disclosure: what is new, how to install, and Shizuku.
            DsButton(
                if (showDetails) com.bloo.bluelink.ui.strings.LocalBlooStrings.current.hideDetails else com.bloo.bluelink.ui.strings.LocalBlooStrings.current.detailsButton,
                onClick = { showDetails = !showDetails },
                modifier = Modifier.fillMaxWidth(),
            )
            AnimatedVisibility(
                visible = showDetails,
                enter = expandEnterSized(Alignment.Top),
                exit = expandExitSized(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
                    if (info != null) {
                        UpdateReleaseNotes(info, hazeState = hazeState, flat = true)
                        if (!seamless) InstallHelp(state, info)
                    }
                    ShizukuSetting(state, vm)
                }
            }
        }
    }
    if (info != null) NestedGlassPanel(hazeState) { body() } else body()

    // The two ways to look for this yourself, always at the foot.
    EnterOnce(expandFrom = Alignment.Top) {
        DsActionList(actions = 
            listOf(
                UiAction(com.bloo.bluelink.ui.strings.LocalBlooStrings.current.checkAction, Icons.Filled.Refresh, ButtonEmphasis.Confirm, enabled = !state.updateChecking, pending = state.updateChecking) { vm.checkForUpdateManually() },
                UiAction(com.bloo.bluelink.ui.strings.LocalBlooStrings.current.releasesButton, Icons.AutoMirrored.Filled.OpenInNew) { context.openExternalUrl(UpdateApi.RELEASES_URL) },
            ),
        )
    }
}

/**
 * How to get past Android's installer, for the tap-through path only. Without Shizuku the OS installer asks every time, and Play Protect's
 * sheet is folded shut by default, so an update looks like it failed when the real answer is "expand it, then tap Install anyway".
 */
@Composable
private fun InstallHelp(state: UiState, info: UpdateInfo) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    run {
        Column(verticalArrangement = Arrangement.spacedBy(GapHairline)) {
            if (!state.shizukuAvailable || !LocalAppearance.current.seamlessInstallShizuku) {
                DsText(
                    strings.installHelpNoShizuku,
                    role = DsTextRole.Muted,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DsText(
                if (info.run.phoneApkUrl != null) strings.installHelpStep1Tap else strings.installHelpStep1Open,
                role = DsTextRole.Secondary,
            )
            DsText(strings.installHelpStep2, role = DsTextRole.Secondary)
        }
    }
}

/** Seamless install is a Shizuku feature: a switch when Shizuku is present, otherwise how to get it. */
@Composable
private fun ShizukuSetting(state: UiState, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    // The switch and the install-it prompt trade places through the card's own content motion, not a snap.
    AnimatedContent(targetState = state.shizukuAvailable, transitionSpec = { expandContentTransform() }, label = "shizukuSetting") { available ->
        Column {
            if (available) {
                DsToggle(strings.installSeamlesslyToggle, LocalAppearance.current.seamlessInstallShizuku) { vm.setSeamlessInstallShizuku(it) }
            } else {
                DsCaption(strings.skipsInstallerCaption)
                DsButton(
                    strings.getShizuku,
                    onClick = { openUrl(context, "https://shizuku.rikka.app/") },
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                )
            }
        }
    }
}

@Composable
private fun PlayUpdateBody(hazeState: HazeState?, primaryInBody: Boolean) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val available by PlayUpdates.available.collectAsStateWithLifecycle()
    val scheme = MaterialTheme.colorScheme

    // Play keeps the copy current; this only says what Play last reported. The same status card as the GitHub track.
    UpdateStatusCard(
        icon = if (available) Icons.Filled.SystemUpdate else AppIcons.CheckCircle,
        tint = if (available) scheme.primary else scheme.onSurfaceVariant,
        title = if (available) strings.playReadyTitle else strings.playUpToDateTitle,
        subtitle = strings.playHandlesUpdates,
        hazeState = hazeState,
    )
    PopVisible(visible = available && primaryInBody, sizeAnimated = true) {
        // Play's own flow does the download and the install; this only opens it.
        MorphButton(
            onClick = { context.hostActivity()?.let { PlayUpdates.start(it) } },
            modifier = Modifier.fillMaxWidth(),
            active = true,
            activeContainerColor = confirmTone().container,
            activeContentColor = confirmTone().content,
            expressive = true,
        ) {
            MorphButtonLabel(Icons.Filled.SystemUpdate, strings.updateInPlayButton, pending = false)
        }
    }
    EnterOnce(expandFrom = Alignment.Top) {
        DsActionList(actions = buildList {
            add(UiAction(strings.checkAction, icon = Icons.Filled.Refresh, emphasis = ButtonEmphasis.Confirm, onClick = { PlayUpdates.refresh(context.applicationContext) }))
        })
    }
    EnterOnce(expandFrom = Alignment.Top) {
        PlayStoreLinks()
    }
}

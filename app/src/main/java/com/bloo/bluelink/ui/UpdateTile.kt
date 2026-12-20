package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.UpdateInfo

import com.bloo.uicommon.UpdateBadgedCard
import com.bloo.uicommon.GlassCardBackdrop
import com.bloo.uicommon.PebbleShell

import com.bloo.uicommon.expandEnterSized
import com.bloo.uicommon.pebbleOpenSizeSpec
import com.bloo.uicommon.expandExitSized

/**
 * The update pebble, pinned below the hero whenever an update is waiting on either track. Its header carries the one primary action; the
 * body is the shared [UpdatePanel], the same one the Settings card shows.
 */

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.update.PlayUpdates
import com.bloo.uicommon.AppIcons
import dev.chrisbanes.haze.HazeState
import com.bloo.bluelink.data.buildLabel

@Composable
internal fun UpdateAvailableTile(
    state: UiState,
    vm: AppViewModel,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    AnimatedVisibility(
        visible = state.updateOffered(),
        enter = expandEnterSized(Alignment.Bottom),
        exit = expandExitSized(Alignment.Bottom),
    ) {
        val context = LocalContext.current
        // Play's answer and the GitHub build are both read here, so the tile can name whichever one is waiting.
        val playAvailable by PlayUpdates.available.collectAsStateWithLifecycle()
        val info = state.updateAvailable?.takeIf { !state.updateTileDismissed }
        // Keyed on the build number so a different build starts collapsed.
        var expanded by rememberSaveable(info?.run?.runNumber) { mutableStateOf(false) }
        // Animates the card's own height as its state changes (the Play and GitHub bodies, the Details disclosure, a new summary).
        UpdateBadgedCard(visible = true, modifier = Modifier.fillMaxWidth(), animateSize = pebbleOpenSizeSpec()) {
            PebbleShell(
                expanded = expanded,
                onToggle = { expanded = !expanded },
                modifier = modifier,
                icon = Icons.Filled.SystemUpdate,
                title = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.updateAvailable,
                summary = if (info != null) {
                    info.run.displayTitle?.takeIf { it.isNotBlank() }
                        ?: buildLabel(info.run.runNumber)
                } else {
                    com.bloo.bluelink.ui.strings.LocalBlooStrings.current.googlePlayWord
                },
                glassBackdrop = { shape, tint -> GlassCardBackdrop(shape, tint, ultra = com.bloo.uicommon.LocalGlassSettings.current.ultraGlass) },
                headerAction = null,
            ) {
                // The header carries the primary action, so the body does not repeat it.
                UpdateCardBody(state, vm, info, playAvailable, hazeState)
            }
        }
    }
}

/**
 * What the update's primary action says and does, in one place. The pebble surfaces it as its header action and the Settings card as a
 * full-width button, so the CHROME differs, but the label, glyph and branch are defined only here.
 */
internal data class UpdateAction(val label: String, val icon: ImageVector, val ready: Boolean)

@Composable
internal fun updateAction(state: UiState, info: UpdateInfo, seamless: Boolean): UpdateAction = UpdateAction(
    label = when {
        state.updateInstalling -> com.bloo.bluelink.ui.strings.LocalBlooStrings.current.updateInstalling
        state.updateApkReady -> if (seamless) com.bloo.bluelink.ui.strings.LocalBlooStrings.current.installNowButton else com.bloo.bluelink.ui.strings.LocalBlooStrings.current.installButton
        state.updateDownloading -> com.bloo.bluelink.ui.strings.LocalBlooStrings.current.updateDownloading
        info.run.phoneApkUrl != null -> com.bloo.bluelink.ui.strings.LocalBlooStrings.current.downloadButton
        else -> com.bloo.bluelink.ui.strings.LocalBlooStrings.current.openReleasePage
    },
    icon = when {
        state.updateApkReady -> AppIcons.CheckCircle
        state.updateDownloading -> Icons.Filled.Download
        else -> Icons.Filled.SystemUpdate
    },
    ready = state.updateApkReady,
)

/** Runs the update's primary action -- download, install, or open the release page. */
internal fun runUpdateAction(state: UiState, vm: AppViewModel, info: UpdateInfo, context: Context, strings: com.bloo.bluelink.ui.strings.BlooStrings) {
    when {
        state.updateApkReady -> vm.installDownloadedUpdate()
        info.run.phoneApkUrl != null -> vm.downloadUpdateInBackground()
        else -> {
            // Dismiss ONLY if the page really opened, so a failed launch doesn't silently cost the user the tile.
            val opened = context.openExternalUrl(info.run.htmlUrl)
            if (opened) vm.dismissUpdate() else vm.reportError(strings.couldntOpenRelease)
        }
    }
}

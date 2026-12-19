package com.bloo.bluelink.ui

import com.bloo.uicommon.DsActionList

import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.UpdateInfo

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole



import com.bloo.uicommon.UiAction
import com.bloo.uicommon.ActionButtons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.update.PlayUpdates
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.ProgressBar
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.SecondaryTextStyle
import dev.chrisbanes.haze.HazeState

/*
 * The update card, one function of the state: the same card for both distributions.
 *  - A Google Play copy hands Play its own flow, and Play owns the download and the install.
 *  - A GitHub copy downloads the APK in place, then installs it: silently through Shizuku when that is on and running, otherwise through
 *    the system installer after the install guide.
 * Progress is the app's own wavy line (ProgressBar). Nothing here keeps a second copy of the update's state: the card reads UiState and
 * Play's availability, and every action goes through the view model.
 */
@Composable
internal fun UpdateCardBody(state: UiState, vm: AppViewModel, info: UpdateInfo?, playAvailable: Boolean, hazeState: HazeState?) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val downloadProgress by vm.updateDownloadProgress.collectAsStateWithLifecycle()
    val seamless = LocalAppearance.current.seamlessInstallShizuku && state.shizukuAvailable

    val status = when {
        playAvailable -> strings.updateOnPlay
        state.updateInstalling -> strings.updateInstalling
        state.updateApkReady -> strings.updateDownloadedReady
        state.updateDownloading -> strings.updateDownloading
        info?.run?.phoneApkUrl != null -> strings.updateReadyDownload
        else -> strings.updateOnGitHub
    }

    // The one primary action, whichever state the update is in. Each branch is the next step, and a busy step is shown but not tappable.
    val primaryLabel: String
    val primaryEnabled: Boolean
    val primaryPending: Boolean
    val primaryOnClick: () -> Unit
    when {
        playAvailable -> {
            primaryLabel = strings.updateButton; primaryEnabled = true; primaryPending = false
            primaryOnClick = { context.hostActivity()?.let { PlayUpdates.start(it) } }
        }
        state.updateInstalling -> {
            primaryLabel = strings.updateInstalling; primaryEnabled = false; primaryPending = true
            primaryOnClick = {}
        }
        state.updateApkReady -> {
            primaryLabel = if (seamless) strings.installNowButton else strings.installButton; primaryEnabled = true; primaryPending = false
            primaryOnClick = { vm.installDownloadedUpdate() }
        }
        state.updateDownloading -> {
            primaryLabel = strings.updateDownloading; primaryEnabled = false; primaryPending = true
            primaryOnClick = {}
        }
        info?.run?.phoneApkUrl != null -> {
            primaryLabel = strings.downloadButton; primaryEnabled = true; primaryPending = false
            primaryOnClick = { vm.downloadUpdateInBackground() }
        }
        else -> {
            primaryLabel = strings.openReleasePage; primaryEnabled = true; primaryPending = false
            primaryOnClick = {
                // Dismiss only if the page really opened: a tap that did nothing must not cost the user the card.
                val url = info?.run?.htmlUrl
                if (url != null && context.openExternalUrl(url)) vm.dismissUpdate() else vm.reportError(strings.couldntOpenRelease)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(GapRow), modifier = Modifier.fillMaxWidth()) {
        DsText(status, role = DsTextRole.Secondary)
        // The wavy line: a share of the download while it runs, indeterminate while the install runs.
        when {
            state.updateDownloading -> ProgressBar(progress = downloadProgress)
            state.updateInstalling -> ProgressBar(progress = null)
        }
        DsActionList(actions = buildList {
            add(UiAction(primaryLabel, emphasis = ButtonEmphasis.Confirm, enabled = primaryEnabled, pending = primaryPending, onClick = primaryOnClick))
            add(UiAction(strings.laterButton, onClick = { vm.snoozeUpdate() }))
        })
        if (!playAvailable && info != null) {
            DsActionList(actions = buildList {
                add(UiAction(strings.releaseNotes, onClick = { context.openExternalUrl(info.run.htmlUrl) }))
            })
        }
    }
}

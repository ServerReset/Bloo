package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.update
import com.bloo.bluelink.update.UpdateCheckResult
import com.bloo.bluelink.wear.WatchPresence
import kotlinx.coroutines.launch

// --- Update checks --

/** Mirrors Play's update answer into UiState so a Play copy's update shows like a GitHub build's. Started once from init. */
internal fun AppViewModel.mirrorPlayUpdates() {
    viewModelScope.launch {
        com.bloo.bluelink.update.PlayUpdates.available.collect { waiting ->
            _state.update { it.copy(playUpdateAvailable = waiting) }
        }
    }
}

/**
 * Shared by cold start and every refreshStatus(); debounced/snoozed internally (see UpdateChecker). [force] bypasses
 * that; [surfaceResult] reports UpToDate/Failed to the snackbar.
 */
internal fun AppViewModel.checkForUpdate(force: Boolean = false, surfaceResult: Boolean = false): kotlinx.coroutines.Job =
    viewModelScope.launch {
        // Decided inside the coroutine: the installer lookup is a binder call, and this runs on the cold-start path.
        // A Play-installed copy updates through Play (PlayUpdates, from MainActivity.onStart); see UpdateRuntime for why this
        // is decided from the installer, not the flavor.
        if (!com.bloo.bluelink.update.UpdateRuntime.usesGitHub(getApplication())) {
            // The same surface either way: Play's answer lands in PlayUpdates.available, which the update panel reads.
            com.bloo.bluelink.update.PlayUpdates.refresh(getApplication())
            if (surfaceResult) reportInfo(strings().checkedWithGooglePlay)
            return@launch
        }
        if (surfaceResult) _updateProgress.update { it.copy(checking = true) }
        try {
            val result = com.bloo.bluelink.update.UpdateChecker.checkPhone(getApplication(), force = force)
            when (result) {
                is UpdateCheckResult.Available -> {
                    val sameBuild = _updateAvailable.value?.run?.runNumber == result.info.run.runNumber
                    _updateAvailable.value = result.info
                    // ("Remind me" sets a snooze, so checkPhone returns UpToDate while snoozed and never reaches here.)
                    _updateProgress.update { it.copy(apkReady = it.apkReady && sameBuild, tileDismissed = false) }
                    // Tell a paired watch about a newer watch build (it has no network of its own); only when a watch is paired.
                    WatchPresence.pushWatchUpdateAdvice(getApplication(), result.info.run)
                    // A manual check also confirms via snackbar, since the tile is not visible from Settings.
                    if (surfaceResult) reportInfo(strings().updateAvailableTpl.replace("%1\$s", com.bloo.bluelink.data.buildLabel(result.info.run.runNumber)))
                }
                is UpdateCheckResult.Failed ->
                    if (surfaceResult) showError(strings().couldNotReachGitHub)
                // else: silent -- next refresh tries again
                is UpdateCheckResult.Skipped -> {
                    // No network call happened (debounce or snooze), so this must not touch updateAvailable.
                }
                is UpdateCheckResult.UpToDate -> {
                    val s = _state.value
                    // Never yank the tile from under in-flight work or a ready-to-install APK, and in
                    // debug builds the screenshot run's made-up offer stays put.
                    val keep = s.updateDownloading || s.updateInstalling || s.updateApkReady ||
                        (com.bloo.bluelink.BuildConfig.DEBUG && DebugAccountTest.offerPinned)
                    if (!keep) {
                        _updateAvailable.value = null
                        _updateProgress.update { it.copy(apkReady = false, tileDismissed = false) }
                    }
                    if (surfaceResult) reportInfo(strings().onLatestBuild)
                }
            }
        } finally {
            _updateProgress.update { it.copy(checking = false) }
        }
    }

/** Settings pulled down: checks for an update, and nothing of the cars', whose own pages are pulled for that. */
fun AppViewModel.refreshSettings() {
    _settingsRefreshing.value = true
    checkForUpdateManually().invokeOnCompletion { _settingsRefreshing.value = false }
}

/** Settings "Check for updates": forces past debounce/snooze and surfaces the result. */
fun AppViewModel.checkForUpdateManually() = checkForUpdate(force = true, surfaceResult = true)

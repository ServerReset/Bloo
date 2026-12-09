package com.bloo.bluelink.ui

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
internal fun AppViewModel.checkForUpdate(force: Boolean = false, surfaceResult: Boolean = false) {
    viewModelScope.launch {
        // Decided inside the coroutine: the installer lookup is a binder call, and this runs on the cold-start path.
        // A Play-installed copy updates through Play (PlayUpdates, from MainActivity.onStart); see UpdateRuntime for why this
        // is decided from the installer, not the flavor.
        if (!com.bloo.bluelink.update.UpdateRuntime.usesGitHub(getApplication())) {
            // The same surface either way: Play's answer lands in PlayUpdates.available, which the update panel reads.
            com.bloo.bluelink.update.PlayUpdates.refresh(getApplication())
            if (surfaceResult) reportInfo("Checked with Google Play.")
            return@launch
        }
        if (surfaceResult) _state.update { it.copy(updateChecking = true) }
        try {
            val result = com.bloo.bluelink.update.UpdateChecker.checkPhone(getApplication(), force = force)
            when (result) {
                is UpdateCheckResult.Available -> {
                    val sameBuild = _updateAvailable.value?.run?.runNumber == result.info.run.runNumber
                    _updateAvailable.value = result.info
                    _state.update {
                        it.copy(
                            updateApkReady = it.updateApkReady && sameBuild,
                            // ("Remind me" sets a snooze, so checkPhone returns UpToDate while snoozed and never reaches here.)
                            updateTileDismissed = false,
                        )
                    }
                    // Tell a paired watch about a newer watch build (it has no network of its own); only when a watch is paired.
                    WatchPresence.pushWatchUpdateAdvice(getApplication(), result.info.run)
                    // A manual check also confirms via snackbar, since the tile is not visible from Settings.
                    if (surfaceResult) reportInfo("Update available: ${com.bloo.bluelink.data.buildLabel(result.info.run.runNumber)}")
                }
                is UpdateCheckResult.Failed ->
                    if (surfaceResult) showError("Couldn't reach GitHub to check for updates.")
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
                        _state.update { it.copy(updateApkReady = false, updateTileDismissed = false) }
                    }
                    if (surfaceResult) reportInfo("You're on the latest build.")
                }
            }
        } finally {
            if (surfaceResult) _state.update { it.copy(updateChecking = false) }
        }
    }
}

/** Settings "Check for updates": forces past debounce/snooze and surfaces the result. */
fun AppViewModel.checkForUpdateManually() = checkForUpdate(force = true, surfaceResult = true)

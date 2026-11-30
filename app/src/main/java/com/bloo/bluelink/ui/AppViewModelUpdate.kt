package com.bloo.bluelink.ui

import com.bloo.bluelink.data.hasPermission
import android.app.Application
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.bloo.bluelink.data.installDownloadedApk
import com.bloo.bluelink.update.UpdateChecker
import com.bloo.bluelink.update.UpdateCleanup
import com.bloo.bluelink.update.UpdateMessages
import com.bloo.bluelink.update.shizukuInstall
import com.bloo.bluelink.work.UpdateReminderWorker
import com.bloo.uicommon.content

// --- In-app update tile: dismiss/snooze, background download, and install --
// The download-progress flow stays on the ViewModel because it must survive the calls.

fun AppViewModel.dismissUpdate() {
    _state.update { it.copy(updateTileDismissed = true) }
}

fun AppViewModel.snoozeUpdate() {
    _state.update { it.copy(updateTileDismissed = true) }
    viewModelScope.launch {
        // Snooze 1 day to match the reminder worker, so a Doze-delayed worker does not hide the tile longer.
        UpdateChecker.snooze(getApplication(), UPDATE_REMINDER_DELAY_MS)
        UpdateReminderWorker.schedule(getApplication())
    }
}

/** The update tile's first tap: downloads the APK in the background with no other UI change. */
fun AppViewModel.downloadUpdateInBackground() {
    val url = _state.value.updateAvailable?.run?.phoneApkUrl
    if (url == null) {
        _state.update { it.copy(message = "Use the browser link to update.") }
        return
    }
    if (_state.value.updateDownloading || _state.value.updateApkReady) return
    // Starting a download means "keep this update": abort any pending dismiss so it cannot hide the finished APK.
    _updateDownloadProgress.value = 0f
    _state.update { it.copy(updateDownloading = true, updateTileDismissed = false) }
    viewModelScope.launch {
        val dest = UpdateCleanup.stagedApkFile(getApplication())
        // Throttled to whole percents: UpdateApi calls back per 64KB, which would recompose the tile hundreds of times a second.
        var lastPercent = -1
        val ok = com.bloo.bluelink.data.UpdateApi.downloadApk(url, dest) { progress ->
            val percent = (progress * 100f).toInt()
            if (percent != lastPercent) {
                lastPercent = percent
                _updateDownloadProgress.value = progress
            }
        }
        _updateDownloadProgress.value = null
        _state.update { it.copy(updateDownloading = false, updateApkReady = ok) }
        if (!ok) {
            _state.update { it.copy(message = UpdateMessages.DOWNLOAD_FAILED) }
        }
    }
}

/**
 * The update tile's second tap, once downloaded: installs silently via Shizuku if opted in and running, otherwise (or
 * on any Shizuku failure) via the system installer.
 */
fun AppViewModel.installDownloadedUpdate() {
    if (!_state.value.updateApkReady) return
    // Guard against re-entry while a seamless install runs, or two installer sessions commit the same APK.
    if (_state.value.updateInstalling) return
    val dest = UpdateCleanup.stagedApkFile(getApplication())
    if (!dest.exists()) {
        _state.update { it.copy(updateApkReady = false, message = "Update file missing. Tap Update to fetch it again.") }
        return
    }
    val installer = shizukuInstall()
    val wantSeamless = appearance.value.seamlessInstallShizuku && installer.isAvailable()
    if (!wantSeamless) {
        // Show the install guide (Play-Protect steps) first; confirmInstallUpdate() runs the real install.
        _state.update { it.copy(showInstallGuide = true) }
        return
    }
    if (!installer.hasPermission()) {
        // The grant arrives on onShizukuPermissionResult, which retries; the APK stays ready meanwhile.
        reportInfo("Grant Shizuku access to install updates silently.")
        installer.requestPermission(SHIZUKU_INSTALL_REQUEST_CODE)
        return
    }
    seamlessInstall(dest)
}

/** Runs the Shizuku silent install off the main thread, falling back to the system installer on any failure. */
private fun AppViewModel.seamlessInstall(dest: java.io.File) {
    if (_state.value.updateInstalling) return
    val ctx = getApplication<Application>()
    // messageType is required: it defaults to error, and the snackbar's colour falls through to red for anything else.
    _state.update { it.copy(updateInstalling = true, message = "Installing update…", messageType = ToastKind.INFO) }
    viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
        val result = shizukuInstall().installApk(dest, ctx.packageName)
        if (result.isFailure) {
            // Silent path failed: clear the in-flight flag and fall back to the system installer.
            launch(kotlinx.coroutines.Dispatchers.Main) {
                _state.update { it.copy(updateInstalling = false) }
                fallbackInstall(dest)
            }
        } else {
            // Success. Usually the OS kills us during the swap, but some OEMs defer the kill after a staged commit.
            launch(kotlinx.coroutines.Dispatchers.Main) {
                _state.update {
                    it.copy(
                        updateInstalling = false,
                        updateApkReady = false,
                        message = UpdateMessages.INSTALLED_REOPEN,
                        messageType = ToastKind.INFO,
                    )
                }
            }
        }
    }
}

/** The tap-through system installer (also the seamless fallback). Reports only if even this cannot launch. */
private fun AppViewModel.fallbackInstall(dest: java.io.File) {
    if (!installDownloadedApk(getApplication<Application>(), dest)) {
        // False also means "sent to the unknown-sources page": then it is that permission, not the installer.
        val needsPermission = !getApplication<Application>().packageManager.canRequestPackageInstalls()
        _state.update {
            it.copy(message = if (needsPermission) "Allow installs for Bloo, then tap Install again." else "Couldn't open the installer. Find Bloo.apk in Downloads.")
        }
    }
}

/** The install guide's Continue button: dismiss it, then hand the staged APK to the system installer. */
fun AppViewModel.confirmInstallUpdate() {
    _state.update { it.copy(showInstallGuide = false) }
    val dest = UpdateCleanup.stagedApkFile(getApplication())
    if (_state.value.updateApkReady && dest.exists()) fallbackInstall(dest)
}

/** The install guide's dismiss (back or scrim tap): leave the APK staged so Install can be tapped again. */
fun AppViewModel.dismissInstallGuide() {
    _state.update { it.copy(showInstallGuide = false) }
}

/** Shizuku permission result from MainActivity; if granted with an update staged, completes the seamless install. */
fun AppViewModel.onShizukuPermissionResult(requestCode: Int, grantResult: Int) {
    if (requestCode != SHIZUKU_INSTALL_REQUEST_CODE) return
    if (grantResult != android.content.pm.PackageManager.PERMISSION_GRANTED) {
        // Info, not error: the normal installer still works.
        reportInfo("Shizuku denied. Using the normal installer.")
        return
    }
    val dest = UpdateCleanup.stagedApkFile(getApplication())
    if (_state.value.updateApkReady && dest.exists()) seamlessInstall(dest)
}

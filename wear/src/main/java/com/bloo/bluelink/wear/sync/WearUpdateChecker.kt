package com.bloo.bluelink.wear

import android.content.Context
import com.bloo.bluelink.data.UpdateApi
import com.bloo.bluelink.data.UpdateGate
import com.bloo.bluelink.data.WorkflowRun
import com.bloo.bluelink.data.installDownloadedApk
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import com.bloo.bluelink.rethrowIfCancellation
import com.bloo.bluelink.suspendRunCatching

/**
 * The watch checks GitHub for its OWN updates over its own connection ([UpdateApi], shared), so an unpaired watch is
 * never stranded. The phone's Data Layer push (`WearDataLayerSync.updateAdvice`) is just a faster path. Lean: one
 * check on open, one download+install on tap.
 */
object WearUpdateChecker {
    private val _available = MutableStateFlow<WorkflowRun?>(null)
    /** The newer watch build, if any. */
    val available: StateFlow<WorkflowRun?> = _available

    private val _downloading = MutableStateFlow(false)
    val downloading: StateFlow<Boolean> = _downloading

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    /**
     * Check GitHub for a newer watch build. No-op on a dev build (run number 0). Best-effort: a failure leaves
     * [available] as-is, so a flaky network never shows a spurious update or error.
     */
    suspend fun check() {
        // The flavour half of UpdateRuntime.usesGitHub (`canSelfInstall && !fromPlayStore`) by hand, since UpdateRuntime is
        // phone-only; the wear flavors carry the same PLAY_DISTRIBUTION flag.
        if (BuildConfig.PLAY_DISTRIBUTION) return
        if (BuildConfig.BUILD_RUN_NUMBER <= 0) return
        val run = suspendRunCatching {
            UpdateApi.fetchLatestSuccessfulRun()
        }.getOrNull() ?: return
        _available.value = run.takeIf {
            it.watchApkUrl != null && UpdateGate.isNewer(it, BuildConfig.BUILD_RUN_NUMBER)
        }
    }

    /** Download the available watch APK and hand it to the system installer. */
    suspend fun downloadAndInstall(context: Context) {
        val run = _available.value ?: return
        val url = run.watchApkUrl ?: return
        if (_downloading.value) return
        _downloading.value = true
        _progress.value = 0f
        _error.value = null
        try {
            // In updates/, the one folder the watch's FileProvider exposes (res/xml/file_paths.xml); elsewhere no installer URI can be made.
            val dest = File(File(context.cacheDir, "updates"), "bloo-watch.apk")
            val ok = withContext(Dispatchers.IO) {
                UpdateApi.downloadApk(url, dest) { _progress.value = it }
            }
            if (!ok) {
                _error.value = wearStringsResolved(context.resources.configuration.locales[0]?.language).downloadFailedWord
                return
            }
            // False when it could only send the user to the "install unknown apps" toggle: report that rather than doing nothing.
            if (!installDownloadedApk(context, dest)) _error.value = wearStringsResolved(context.resources.configuration.locales[0]?.language).allowInstallsWord
        } catch (t: Throwable) {
            // A cancelled download is not a failed one.
            rethrowIfCancellation(t)
            _error.value = t.message ?: wearStringsResolved(context.resources.configuration.locales[0]?.language).updateFailedWord
        } finally {
            _downloading.value = false
        }
    }
}

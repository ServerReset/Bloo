package com.bloo.bluelink

import com.bloo.uicommon.DsSubtle

import com.bloo.uicommon.DsGroup

import com.bloo.uicommon.DsButton


import com.bloo.uicommon.SettingsGroup


import com.bloo.uicommon.MutedText

import com.bloo.uicommon.copyText

import com.bloo.bluelink.data.hasPermission
import com.bloo.bluelink.ui.openExternalUrl
import com.bloo.uicommon.ProgressBar
import com.bloo.bluelink.data.downloadLabel
import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.UpdateApi
import com.bloo.bluelink.data.installDownloadedApk
import com.bloo.bluelink.update.shizukuInstall
import com.bloo.bluelink.update.UpdateCheckResult
import com.bloo.bluelink.update.UpdateChecker
import com.bloo.bluelink.update.UpdateRuntime
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.bloo.uicommon.GapSection
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.ui.PlayStoreLinks
import com.bloo.bluelink.update.UpdateCleanup
import com.bloo.bluelink.update.UpdateMessages
import com.bloo.uicommon.MorphTextButton

/**
 * Shows a selectable, copyable crash report after an uncaught exception (see [BlooApplication]).
 * No dependency on BlooTheme/AppViewModel, which may be what crashed; [SettingsGroup] and
 * [MorphTextButton] are safe since their locals default to off with no provider.
 *
 * Runs in a fresh process (the handler kills the old one), so the update buttons can use the
 * normal pipeline ([UpdateChecker]/[UpdateApi]/[shizukuInstall]).
 */
class CrashActivity : ComponentActivity() {
    companion object {
        /** The full report (device/build info, stack trace, [AppLog] history), despite the name. */
        const val EXTRA_STACK_TRACE = "stack_trace"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val report = intent.getStringExtra(EXTRA_STACK_TRACE) ?: "(no crash report captured)"
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(GapSection),
                    ) {
                        Header()
                        UpdateRecoveryPanel(apkFile = UpdateCleanup.stagedApkFile(this@CrashActivity))
                        CrashLog(report)
                    }
                }
            }
        }
    }

    private fun restartApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        startActivity(intent)
        finish()
    }

    @Composable
    private fun Header() {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.Autorenew,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Text("Bloo crashed", style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(GapSection))
        DsButton("Restart Bloo", onClick = ::restartApp)
    }

    @Composable
    private fun UpdateRecoveryPanel(apkFile: File) {
        val context = LocalContext.current
        // A Play-installed copy, or a build with no installer, is never offered a GitHub download
        // (same rule as SettingsHeader's card; see UpdateRuntime).
        if (!UpdateRuntime.usesGitHub(context)) {
            DsGroup("Update") {
                DsSubtle("Google Play keeps this copy up to date.")
                PlayStoreLinks()
            }
            return
        }
        val scope = rememberCoroutineScope()
        var checking by remember { mutableStateOf(false) }
        var checkResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
        var downloading by remember { mutableStateOf(false) }
        var downloadProgress by remember { mutableFloatStateOf(0f) }
        var installing by remember { mutableStateOf(false) }
        // Starts false even if an APK exists: a leftover from a prior session may be stale or partial.
        // Only a download completed on this screen enables Install.
        var apkReady by remember { mutableStateOf(false) }
        var statusMessage by remember { mutableStateOf<String?>(null) }

        DsGroup("Update") {
            DsSubtle("Grab a fresh build without leaving this screen.")

            DsButton(
                label = if (checking) "Checking…" else "Check for updates",
                enabled = !checking && !downloading && !installing,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    checking = true
                    statusMessage = null
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { UpdateChecker.checkPhone(context, force = true) }
                        checkResult = result
                        checking = false
                        statusMessage = when (result) {
                            is UpdateCheckResult.UpToDate -> "Already on the latest build."
                            is UpdateCheckResult.Skipped -> "Couldn't check just now. Try again."
                            is UpdateCheckResult.Failed -> result.error ?: "Couldn't reach GitHub."
                            is UpdateCheckResult.Available -> null
                        }
                    }
                },
            )

            if (apkReady && !downloading) {
                DsButton(
                    label = if (installing) "Installing…" else "Install now",
                    enabled = !installing,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        installing = true
                        statusMessage = "Installing…"
                        scope.launch(Dispatchers.IO) {
                            val seamless = shizukuInstall().isAvailable() && shizukuInstall().hasPermission()
                            val ok = if (seamless) {
                                shizukuInstall().installApk(apkFile, context.packageName).isSuccess
                            } else {
                                false
                            }
                            withContext(Dispatchers.Main) {
                                installing = false
                                if (ok) {
                                    statusMessage = UpdateMessages.INSTALLED_REOPEN
                                } else if (!installDownloadedApk(context, apkFile)) {
                                    statusMessage = "Couldn't open the installer. Find Bloo.apk in your downloads."
                                } else {
                                    statusMessage = "Opening the installer…"
                                }
                            }
                        }
                    },
                )
            }

            val info = (checkResult as? UpdateCheckResult.Available)?.info
            if (info != null) {
                Text("Build ${info.run.runNumber} is available.", style = MaterialTheme.typography.bodySmall)
                DsButton(
                    label = if (downloading) downloadLabel(downloadProgress) else "Download build ${info.run.runNumber}",
                    enabled = !downloading,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val url = info.run.phoneApkUrl
                        if (url == null) {
                            statusMessage = "No direct download for this build. Use GitHub instead."
                            return@DsButton
                        }
                        downloading = true
                        downloadProgress = 0f
                        statusMessage = null
                        scope.launch {
                            val ok = UpdateApi.downloadApk(url, apkFile) { downloadProgress = it }
                            downloading = false
                            apkReady = ok
                            statusMessage = if (ok) null else UpdateMessages.DOWNLOAD_FAILED
                        }
                    },
                )
            }

            if (downloading) {
                ProgressBar(downloadProgress)
            }

            statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

            DsButton(
                "Open GitHub instead",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    context.openExternalUrl(UpdateApi.RELEASES_URL)
                },
            )
        }
    }

    @Composable
    private fun CrashLog(report: String) {
        val clipboard = LocalClipboard.current
        val clipboardScope = rememberCoroutineScope()
        DsGroup("Crash report") {
            DsSubtle("Copy this and send it back.")
            DsButton(
                "Copy",
                icon = Icons.Filled.ContentCopy,
                onClick = {
                    clipboardScope.launch { clipboard.copyText("bloo crash log", report) }
                },
            )
            SelectionContainer {
                Text(report, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

package com.bloo.bluelink.ui

import com.bloo.uicommon.DsToggle
import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton




import com.bloo.uicommon.BlooTextField

import com.bloo.uicommon.BodySmallText
import com.bloo.uicommon.BodyMediumText

import com.bloo.uicommon.ToggleRow

import com.bloo.bluelink.data.downloadLabel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.UpdateApi
import com.bloo.bluelink.data.WorkflowRun
import com.bloo.bluelink.wear.PhoneWatchSyncService
import com.bloo.bluelink.wear.WatchInstall
import com.bloo.bluelink.wear.newWatchInstaller
import com.bloo.bluelink.wear.WatchPresence
import com.bloo.uicommon.ProgressBar
import com.bloo.uicommon.SecondaryTextStyle
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.ActionRow
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton
import com.bloo.bluelink.update.UpdateRuntime
import com.bloo.uicommon.MorphActionButton

private enum class WatchSetupStep { Prepare, Pair, Install, Done }

/**
 * "Set up watch". The watch app is not on Google Play and never will be, so the first install goes
 * over the watch's own Wireless debugging: the phone pairs with it, streams the watch APK from the
 * project's builds, and sideloads it ([WatchAdbInstaller]). Nothing is typed into a computer.
 *
 * The APK is prefetched in the background the moment the flow opens, so by the time pair and connect
 * are done the push is quick. The bytes are dropped when the dialog leaves.
 */
@Composable
internal fun SetupWatchDialog(phoneName: String, onDismiss: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    // The Play build ships no phone-side installer (no ADB library or permissions): on Play the watch gets Bloo from
    // the Play Store itself, and the sideload-signed APK could not replace a Play-signed watch app.
    if (!UpdateRuntime.usesGitHub(context)) {
        GlassAlertDialog(
            onDismissRequest = onDismiss,
            icon = Icons.Filled.Watch,
            title = strings.setupWatchTitle,
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
                    BodyMediumText(strings.watchPlayBody)
                    DsCaption(
                        strings.watchPlayHowTo,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            buttons = {
                Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
                    PlayStoreLinks()
                    ActionRow(spacing = GapGroup) { DsButton(strings.close, onClick = onDismiss) }
                }
            },
        )
        return
    }
    val scope = rememberCoroutineScope()
    val watch by WatchPresence.watch.collectAsStateWithLifecycle()
    var update by remember { mutableStateOf<WorkflowRun?>(null) }
    LaunchedEffect(Unit) { update = UpdateApi.fetchLatestSuccessfulRun() }
    val apkUrl = update?.watchApkUrl

    // The ADB key pair is made up fresh for this setup (RSA keygen, so off the main thread) and
    // dropped with the dialog.
    var installer by remember { mutableStateOf<WatchInstall?>(null) }
    LaunchedEffect(Unit) {
        installer = withContext(Dispatchers.Default) { newWatchInstaller() }
    }

    // Prefetched watch APK: downloaded in the background while the user is still pairing.
    var apk by remember { mutableStateOf<ByteArray?>(null) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var downloadError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(installer, apkUrl) {
        val held = installer ?: return@LaunchedEffect
        val url = apkUrl ?: return@LaunchedEffect
        if (apk != null) return@LaunchedEffect
        downloadError = null
        held.download(url) { downloadProgress = it }
            .onSuccess { apk = it }
            .onFailure { downloadError = it.message }
    }

    DisposableEffect(installer) {
        val held = installer
        onDispose {
            if (held != null) Thread { runCatching { held.close() } }.start()
            // Drop the prefetched APK with the dialog: nothing keeps several MB of it resident after
            // the install, success or not.
            apk = null
        }
    }

    var step by remember { mutableStateOf(WatchSetupStep.Prepare) }
    var host by remember { mutableStateOf("") }
    var pairPort by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var connectPort by remember { mutableStateOf("") }

    // Prefill the watch's address with this phone's first three Wi-Fi octets (same network); only fills an empty field.
    LaunchedEffect(step) {
        if (step == WatchSetupStep.Pair && host.isBlank()) phoneWifiPrefix()?.let { host = it }
    }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var installProgress by remember { mutableFloatStateOf(0f) }

    // The "have you done this" checklist on the first step; Start stays disabled until all are ticked,
    // so the user is not dropped into a pair screen unprepared.
    var checkedWifi by remember { mutableStateOf(false) }
    var checkedDebug by remember { mutableStateOf(false) }
    var checkedPair by remember { mutableStateOf(false) }
    val checklistReady = checkedWifi && checkedDebug && checkedPair

    fun report(result: Result<Unit>, ok: () -> Unit) {
        busy = false
        failed = result.isFailure
        status = result.exceptionOrNull()?.let { it.message ?: strings.somethingWrong }
        if (result.isSuccess) ok()
    }

    GlassAlertDialog(
        onDismissRequest = onDismiss,
        icon = Icons.Filled.Watch,
        title = strings.setupWatchTitle,
        text = {
            when (step) {
                WatchSetupStep.Prepare -> {
                    if (watch != null) {
                        BodyMediumText(strings.watchConnectedTpl.replace("%1\$s", watch?.name?.ifBlank { strings.yourWatch } ?: strings.yourWatch).replace("%2\$s", phoneName))
                    } else {
                        BodyMediumText(strings.watchSideloadIntroTpl.replace("%1\$s", phoneName))
                        BodyMediumText(strings.watchStep1)
                        BodyMediumText(strings.watchStep2)
                        BodyMediumText(strings.watchStep3)
                        BodyMediumText(strings.watchStep4)
                        BodyMediumText(strings.watchTickAllThree)
                        Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
                            DsToggle(strings.watchCheckWifi, checkedWifi) { checkedWifi = it }
                            DsToggle(strings.watchCheckDebug, checkedDebug) { checkedDebug = it }
                            DsToggle(strings.watchCheckPair, checkedPair) { checkedPair = it }
                        }
                    }
                }
                WatchSetupStep.Pair -> {
                    BodyMediumText(strings.watchPairOpen)
                    SetupField(host, { host = it }, strings.watchFieldIp, KeyboardType.Uri)
                    Row(horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                        SetupField(pairPort, { pairPort = it.filter(Char::isDigit) }, strings.watchFieldPairingPort, KeyboardType.Number, Modifier.weight(1f))
                        SetupField(code, { code = it.filter(Char::isDigit).take(6) }, strings.watchFieldPairingCode, KeyboardType.Number, Modifier.weight(1f))
                    }
                    DsCaption(
                        strings.watchPairCodeHint,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                WatchSetupStep.Install -> {
                    BodyMediumText(strings.watchInstallBackBody)
                    SetupField(connectPort, { connectPort = it.filter(Char::isDigit) }, strings.watchFieldConnectionPort, KeyboardType.Number)
                    if (downloadError != null) {
                        DsCaption(strings.watchDownloadFailedTpl.replace("%1\$s", downloadError ?: ""), color = MaterialTheme.colorScheme.error)
                    } else if (busy) {
                        // The install itself streams several MB over ADB, which is the slow part; show
                        // a bar so it does not look hung.
                        ProgressBar(if (installProgress in 0.01f..0.99f) installProgress else 1f)
                    } else if (apk == null) {
                        DsCaption(downloadLabel(downloadProgress, strings.watchFetching), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ProgressBar(downloadProgress)
                    }
                    DsCaption(
                        strings.watchInstallKeepOpen,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                WatchSetupStep.Done -> {
                    BodyMediumText(strings.watchDoneInstalledTpl.replace("%1\$s", phoneName))
                    // The security nudge, now that the flow switches it off for the user where it can.
                    DsCaption(
                        strings.watchDoneSecurityNote,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            status?.let {
                DsText(
                    it,
                    role = DsTextRole.Secondary,
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        buttons = {
            val ready = installer != null && !busy
            when (step) {
                WatchSetupStep.Prepare -> if (watch != null && apkUrl != null) {
                    MorphActionButton(
                        label = strings.watchSendToWatch,
                        icon = Icons.Filled.Watch,
                        onClick = {
                            PhoneWatchSyncService.pushWatchApk(context, apkUrl)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        emphasis = ButtonEmphasis.Confirm,
                    )
                } else if (watch == null) {
                    MorphActionButton(
                        label = strings.watchCheckPair,
                        icon = Icons.Filled.Watch,
                        onClick = { step = WatchSetupStep.Pair },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = checklistReady,
                    )
                }
                WatchSetupStep.Pair -> MorphActionButton(
                    label = strings.watchPairButton,
                    icon = Icons.Filled.Watch,
                    enabled = ready && host.isNotBlank() && pairPort.isNotBlank() && code.length == 6,
                    pending = busy,
                    onClick = {
                        val held = installer ?: return@MorphActionButton
                        busy = true
                        status = strings.watchStatusPairing
                        failed = false
                        scope.launch {
                            report(held.pairWith(host, pairPort.toInt(), code)) { step = WatchSetupStep.Install; status = null }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    emphasis = ButtonEmphasis.Confirm,
                )
                WatchSetupStep.Install -> MorphActionButton(
                    label = strings.watchInstallButton,
                    icon = Icons.Filled.Watch,
                    enabled = ready && connectPort.isNotBlank() && apk != null,
                    pending = busy,
                    onClick = {
                        val held = installer ?: return@MorphActionButton
                        val bytes = apk ?: return@MorphActionButton
                        busy = true
                        failed = false
                        installProgress = 0.15f
                        scope.launch {
                            status = strings.watchStatusConnecting
                            val connected = held.connectTo(host, connectPort.toInt()).let { primary ->
                                if (primary.isSuccess || pairPort.isBlank() || pairPort == connectPort) primary
                                else held.connectTo(host, pairPort.toInt())
                            }
                            if (connected.isFailure) return@launch report(connected) {}
                            status = strings.watchStatusInstalling
                            installProgress = 0.55f
                            val installed = held.install(bytes)
                            if (installed.isSuccess) {
                                // Best effort: switch the watch's Wireless debugging back off for the
                                // user; the Done step still reminds them in case it no-op'd.
                                status = strings.watchStatusTurningOff
                                held.disableWirelessDebugging()
                            }
                            report(installed) { step = WatchSetupStep.Done; status = null; apk = null }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    emphasis = ButtonEmphasis.Confirm,
                )
                WatchSetupStep.Done -> Unit
            }
            DsButton(
                label = if (step == WatchSetupStep.Done) strings.nextDone else strings.close,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

@Composable
private fun SetupField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    keyboard: KeyboardType,
    modifier: Modifier = Modifier,
) {
    BlooTextField(
        value = value,
        onValueChange = onChange,
        label = { DsText(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * This phone's own Wi-Fi IPv4 address, trimmed to the first three octets with a trailing dot
 * ("192.168.1."), so the watch's address (same network) only needs its last octet typed. Null when
 * there is no Wi-Fi address (e.g. on cellular).
 */
private fun phoneWifiPrefix(): String? = runCatching {
    NetworkInterface.getNetworkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback && it.name.startsWith("wlan") }
        .flatMap { it.inetAddresses.toList() }
        .filterIsInstance<Inet4Address>()
        .firstOrNull()
        ?.hostAddress
        ?.substringBeforeLast('.')
        ?.plus(".")
}.getOrNull()

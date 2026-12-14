package com.bloo.bluelink.ui

import com.bloo.uicommon.ConfirmCancelButtons
import com.bloo.uicommon.DsActionList

import com.bloo.uicommon.DsGroup
import com.bloo.uicommon.DsToggle

import com.bloo.bluelink.design.DsCard

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.hapticClickable


import com.bloo.uicommon.SettingsGroup
import com.bloo.uicommon.outlinedPanel


import com.bloo.uicommon.ExpandVisibility


import com.bloo.uicommon.copyText

import com.bloo.uicommon.StatusRow
import com.bloo.uicommon.ToggleRow

import com.bloo.bluelink.BuildConfig
import com.bloo.uicommon.UiAction
import com.bloo.uicommon.ActionButtons
import com.bloo.bluelink.data.LogRedactor

import com.bloo.bluelink.data.LogReport

import androidx.compose.runtime.mutableIntStateOf

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.IconBadge
import com.bloo.uicommon.PrimaryTextStyle
import com.bloo.uicommon.SecondaryTextStyle
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.bluelink.data.ActivityLogFile
import com.bloo.bluelink.data.AiAvailability
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.DiagSettings
import com.bloo.bluelink.data.LogLevel
import com.bloo.bluelink.data.saveToDownloads
import com.bloo.bluelink.perf.PerfFile
import com.bloo.bluelink.perf.PerfMonitor
import com.bloo.uicommon.MorphTextButton

/**
 * The "Logs & reports" card: one report to send (the device, the activity log and, with Advanced logging, the performance log), private
 * details taken out unless shown on purpose, a guide to sending it on GitHub, and the specialist tools folded away underneath.
 */
@Composable
internal fun DebugCardContent(
    vm: AppViewModel,
    clipboardScope: CoroutineScope,
    clipboard: Clipboard,
    aiAvailability: AiAvailability? = null,
) {
    // The log is read only while this card is composed, not at the Settings root, where it re-copied on every log line.
    val logsVersion by vm.logsVersion.collectAsStateWithLifecycle()
    // Newest first: the latest line is the first thing seen.
    val logs = remember(logsVersion) { vm.logSnapshot().asReversed() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var level by remember { mutableStateOf(DiagSettings.level) }
    // Private details go into the NEXT report only, and only after two confirmations; then it is back to taken out.
    var keepPrivateNext by remember { mutableStateOf(false) }
    var privateStep by remember { mutableIntStateOf(0) }
    /** Builds the report off the main thread, hands it to [deliver], and puts private details back to taken out. */
    fun withReport(deliver: suspend (String) -> Unit) {
        val keep = keepPrivateNext
        keepPrivateNext = false
        scope.launch { deliver(LogReport.build(context, keepPrivate = keep)) }
    }
    DsCard("Logs & reports", Icons.Filled.BugReport, vm, status = if (level == LogLevel.OFF) "Logging off" else "${logs.size} log lines") {
        Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            DsGroup("Logging", description = "Simple logs what the app does. Advanced also times every frame (a little slower). Off logs nothing.") {
                EnumSegmented(
                    entries = LogLevel.entries,
                    selected = level,
                    label = { when (it) { LogLevel.OFF -> "Off"; LogLevel.SIMPLE -> "Simple"; LogLevel.ADVANCED -> "Advanced" } },
                    onSelect = { choice -> vm.setLogLevel(choice); level = choice },
                )
            }
            DsGroup("Send a report") {
                DsCaption(
                    if (keepPrivateNext) "The next report includes your VINs, car names, email and places."
                    else "One file with everything needed. VINs, names, emails, places and tokens are taken out.",
                )
                DsActionList(actions = buildList {
                    add(UiAction("Save to Downloads", emphasis = ButtonEmphasis.Confirm, onClick = {
                            withReport { text ->
                                val where = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    saveToDownloads(context, "bloo-report-${fileStamp()}.txt", text)
                                }
                                vm.reportInfo(if (where != null) "Saved to $where" else "Couldn't save the report")
                            }
                        }))
                    add(UiAction("Copy", onClick = {
                        withReport { text ->
                            val whole = clipboard.copyText("Bloo report", text)
                            vm.reportInfo(if (whole) "Report copied" else "Report copied, shortened: Save to Downloads has all of it")
                        }
                    }))
                    add(UiAction("Share", onClick = {
                        withReport { text ->
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_SUBJECT, "Bloo report")
                                putExtra(android.content.Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(android.content.Intent.createChooser(send, "Send the report"))
                        }
                    }))
                })
                if (keepPrivateNext) {
                    MorphTextButton("Take private details out again", onClick = { keepPrivateNext = false })
                } else {
                    MorphTextButton("Include private details…", onClick = { privateStep = 1 }, emphasis = ButtonEmphasis.Deny)
                }
            }
            DsGroup("How to send a log on GitHub") {
                LogGuideStep(1, "Turn logging on above: Simple for a problem, Advanced for slowness.")
                LogGuideStep(2, "Make it happen again. For slowness, use the app for a minute or run the benchmark under More tools.")
                LogGuideStep(3, "Tap Open issue with log: it opens filled in with your build, phone and the newest log lines, private details removed. The whole report is copied too, to paste if needed.")
                LogGuideStep(4, "Say what you did and what happened, and submit. Or Save to Downloads above and attach the file.")
                DsActionList(actions = 
                    listOf(
                        UiAction("Open issue with log", Icons.Filled.BugReport, ButtonEmphasis.Confirm) {
                            val keep = keepPrivateNext
                            keepPrivateNext = false
                            scope.launch {
                                val report = LogReport.build(context, keepPrivate = keep)
                                clipboard.copyText("Bloo report", report)
                                openUrl(context, GitHubIssue.url(withLog = report))
                                vm.reportInfo("The whole report is copied too: paste it into the issue if more is needed")
                            }
                        },
                        UiAction("Open a GitHub issue") { openUrl(context, GitHubIssue.url(withLog = null)) },
                    ),
                )
            }
            var toolsOpen by remember { mutableStateOf(false) }
            MorphTextButton(if (toolsOpen) "Hide tools" else "More tools", onClick = { toolsOpen = !toolsOpen })
            ExpandVisibility(toolsOpen) {
                Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
                    DsGroup("Performance", description = "The benchmark scrolls and swipes by itself with each effect on and off (about two minutes: don't touch the phone). Its report saves to Downloads. A trace records every thread for ten seconds.") {
                        DsActionList(actions = buildList {
                            add(UiAction("Run effects benchmark", emphasis = ButtonEmphasis.Confirm, onClick = {
                                    PerfMonitor.reset()
                                    com.bloo.bluelink.perf.PerfBench.pending = true
                                    AppLog.log("Effects benchmark: waiting for a car page")
                                    vm.reportInfo("Go back to a car's page: the benchmark starts there")
                                }))
                            add(UiAction("Record 10 s trace", onClick = { PerfMonitor.recordTrace(context) }))
                            add(UiAction("Reset timings", onClick = { PerfMonitor.reset() }))
                        })
                        var pause by remember { mutableStateOf(com.bloo.uicommon.PerfOverrides.pauseBlurOnSwipe) }
                        DsToggle(
                            "Pause glass blur during swipes",
                            checked = pause,
                            description = "A trial: glass drops its blur while you swipe between cars. Off again on restart.",
                            onChange = {
                                pause = it
                                com.bloo.bluelink.perf.PerfBench.userPause = it
                                com.bloo.uicommon.PerfOverrides.pauseBlurOnSwipe = it
                                AppLog.log("Trial: pause glass blur during swipes ${if (it) "on" else "off"}")
                            },
                        )
                    }
                    DsGroup("This device") {
                        DebugSettingsPanel(onCopyToClipboard = { text ->
                            clipboardScope.launch { clipboard.copyText("bloo debug", LogRedactor.redact(text)) }
                        })
                        StatusRow("On-device AI (Gemini Nano)", aiAvailability?.describe() ?: "Checking…")
                        MorphTextButton("Check again", onClick = { vm.reprobeAi() })
                    }
                    DsGroup("Recent activity", description = "The newest lines. The full report has every line, private details removed.") {
                        if (logs.isEmpty()) {
                            DsCaption("No activity yet.")
                        } else {
                            val logStyle = SecondaryTextStyle()
                            SelectionContainer {
                                androidx.compose.foundation.lazy.LazyColumn(
                                    Modifier.fillMaxWidth().heightIn(max = 300.dp),
                                    state = androidx.compose.foundation.lazy.rememberLazyListState(),
                                ) {
                                    items(logs.size) { i ->
                                        androidx.compose.material3.Text(logs[i], style = logStyle, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }
                        }
                        MorphTextButton("Clear the log", onClick = { vm.clearLogs() }, emphasis = ButtonEmphasis.Deny)
                    }
                }
            }
        }
    }
    // Two confirmations before a report may carry private details, and then only the next one.
    if (privateStep == 1) {
        GlassAlertDialog(
            onDismissRequest = { privateStep = 0 },
            title = "Include private details?",
            icon = AppIcons.Warning,
            text = { DsCaption("The next report would include your cars' VINs and names, your email address and where your cars have been. Only do this if the person fixing the problem asks for it.") },
            buttons = { ConfirmCancelButtons("Continue", onConfirm = { privateStep = 2 }, onCancel = { privateStep = 0 }, confirmEmphasis = ButtonEmphasis.Deny) },
        )
    } else if (privateStep == 2) {
        GlassAlertDialog(
            onDismissRequest = { privateStep = 0 },
            title = "Are you sure?",
            icon = AppIcons.Warning,
            text = { DsCaption("Anyone who sees the report can read these details (on GitHub, everyone). Next report only.") },
            buttons = {
                ConfirmCancelButtons(
                    "Include them",
                    onConfirm = { keepPrivateNext = true; privateStep = 0; AppLog.log("The next report will include private details (confirmed twice)") },
                    onCancel = { privateStep = 0 },
                    confirmEmphasis = ButtonEmphasis.Deny,
                )
            },
        )
    }
}

/** One numbered step of the "send a log" guide. */
@Composable
private fun LogGuideStep(n: Int, text: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GapRow)) {
        com.bloo.uicommon.TitleText("$n.", color = MaterialTheme.colorScheme.primary)
        DsCaption(text, modifier = Modifier.weight(1f))
    }
}

/** "Credits" card content -- see the call site in [SettingsScreen] for context. */
@Composable
internal fun CreditsCardContent(vm: AppViewModel) {
                DsCard("Credits", AppIcons.Info, vm) {
                    Column {
                        val credits = remember {
                            listOf(
                                CreditEntry(
                                    "Coil",
                                    "Image loading throughout the app: car photos, map tiles, everything.",
                                    "https://github.com/coil-kt/coil",
                                    Icons.Filled.Image,
                                ),
                                CreditEntry(
                                    "Haze",
                                    "Real backdrop blur behind the status bar and the full-screen map sheet.",
                                    "https://github.com/chrisbanes/haze",
                                    Icons.Filled.BlurOn,
                                ),
                                CreditEntry(
                                    "i5-AutoLock",
                                    "AutoLock ported from Vel-San's original reference implementation.",
                                    "https://github.com/Vel-San/i5-AutoLock",
                                    AppIcons.Lock,
                                ),
                                CreditEntry(
                                    "Jetpack Compose",
                                    "The Compose toolkit the whole app is built with.",
                                    "https://developer.android.com/jetpack/compose",
                                    Icons.Filled.Widgets,
                                ),
                                CreditEntry(
                                    "Kotlin",
                                    "The language everything here, front to back, is written in.",
                                    "https://kotlinlang.org",
                                    Icons.Filled.Code,
                                ),
                                CreditEntry(
                                    "kotlinx.serialization",
                                    "Every persisted setting and cached response.",
                                    "https://github.com/Kotlin/kotlinx.serialization",
                                    Icons.Filled.DataObject,
                                ),
                                CreditEntry(
                                    "OkHttp",
                                    "Every network request this app makes.",
                                    "https://square.github.io/okhttp",
                                    Icons.Filled.Language,
                                ),
                                CreditEntry(
                                    "OpenStreetMap",
                                    "Map tiles: © OpenStreetMap contributors.",
                                    "https://www.openstreetmap.org/copyright",
                                    Icons.Filled.Map,
                                ),
                                CreditEntry(
                                    "Shizuku",
                                    "Optional silent-install path for updates, skipping the manual \"Install anyway\" prompt.",
                                    "https://github.com/RikkaApps/Shizuku",
                                    Icons.Filled.AdminPanelSettings,
                                ),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
                            credits.forEach { entry -> CreditRow(entry) }
                        }
                    }
                }
}

/** One entry in the Credits card -- see [CreditRow]. */
private data class CreditEntry(
    val name: String,
    val description: String,
    val url: String,
    val icon: ImageVector,
)

@Composable
private fun CreditRow(entry: CreditEntry) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().outlinedPanel(), horizontalArrangement = Arrangement.spacedBy(GapSection)) {
        IconBadge(
            entry.icon,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            size = 40.dp,
            iconSize = 20.dp,
        )
        Column(Modifier.weight(1f)) {
            com.bloo.uicommon.TitleText(entry.name, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            DsCaption(entry.description)
            Spacer(Modifier.height(GapHairline))
            // The link itself is the tap target (clip+clickable on this wrapContentWidth Row), so it doesn't stretch across
            // the card or make the icon and name look tappable.
            Row(
                Modifier.clip(TinyShape)
                    .hapticClickable { openUrl(context, entry.url) }
                    .wrapContentWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GapHairline),
            ) {
                DsText(
                    entry.url.removePrefix("https://").removePrefix("http://"),
                    role = DsTextRole.Secondary,
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = TextDecoration.Underline,
                )
                com.bloo.uicommon.BlooIcon(Icons.AutoMirrored.Filled.OpenInNew, size = com.bloo.uicommon.IconSize.Chip, tint = MaterialTheme.colorScheme.primary, description = "Open link")
            }
        }
    }
}

/** A stamp for a saved file's name: sortable, and different each time. */
private fun fileStamp(): String = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())

/** A new GitHub issue, filled in from this app: the build, the phone and, if given, the newest part of the (redacted) report. */
internal object GitHubIssue {
    private const val NEW_ISSUE = "https://github.com/ServerReset/Bloo/issues/new"

    /** GitHub turns away links much past 8 000 characters, encoding included: the log is cut to keep the whole link under this. */
    private const val MAX_URL = 7_500

    fun url(withLog: String?): String {
        // The newest part of the log that fits: halved until the encoded link is short enough.
        var take = withLog?.length ?: 0
        while (true) {
            val link = "$NEW_ISSUE?body=" + android.net.Uri.encode(body(withLog?.takeLast(take)))
            if (link.length <= MAX_URL || take == 0) return link
            take /= 2
        }
    }

    private fun body(withLog: String?): String {
        return buildString {
            appendLine("**What happened**")
            appendLine()
            appendLine("**What I expected**")
            appendLine()
            appendLine("---")
            appendLine("Build ${BuildConfig.BUILD_RUN_NUMBER} (${BuildConfig.VERSION_NAME})")
            appendLine("${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
            appendLine("Logging: ${DiagSettings.level}")
            if (withLog != null) {
                appendLine()
                appendLine("<details><summary>Log (newest part, private details taken out)</summary>")
                appendLine()
                appendLine("```")
                appendLine(withLog)
                appendLine("```")
                appendLine("</details>")
            }
        }
    }
}

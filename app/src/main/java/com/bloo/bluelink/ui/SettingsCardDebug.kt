package com.bloo.bluelink.ui

import com.bloo.uicommon.ConfirmCancelButtons
import com.bloo.uicommon.DsActionList

import com.bloo.uicommon.DsGroup

import com.bloo.bluelink.design.DsCard

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.hapticClickable


import com.bloo.uicommon.outlinedPanel


import com.bloo.uicommon.ExpandVisibility


import com.bloo.uicommon.copyText

import com.bloo.uicommon.StatusRow

import com.bloo.bluelink.BuildConfig
import com.bloo.uicommon.UiAction
import com.bloo.bluelink.data.LogRedactor

import com.bloo.bluelink.data.LogReport

import androidx.compose.runtime.mutableIntStateOf

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.IconBadge
import com.bloo.uicommon.SecondaryTextStyle
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.bluelink.data.AiAvailability
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.DiagSettings
import com.bloo.bluelink.data.LogLevel
import com.bloo.bluelink.data.saveToDownloads
import com.bloo.bluelink.perf.PerfMonitor
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.MorphChip
import com.bloo.uicommon.GlassAlertDialog
import com.bloo.uicommon.TinyShape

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
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    // The log is read only while this card is composed, not at the Settings root, where it re-copied on every log line.
    val logsVersion by vm.logsVersion.collectAsStateWithLifecycle()
    // Newest first: the latest line is the first thing seen.
    val logs = remember(logsVersion) { vm.logSnapshot().asReversed() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var level by remember { mutableStateOf(DiagSettings.level) }
    var seatProbe by remember { mutableStateOf(DiagSettings.seatProbe) }
    // Private details go into the NEXT report only, and only after two confirmations; then it is back to taken out.
    var keepPrivateNext by remember { mutableStateOf(false) }
    var privateStep by remember { mutableIntStateOf(0) }
    /** Builds the report off the main thread, hands it to [deliver], and puts private details back to taken out. */
    fun withReport(deliver: suspend (String) -> Unit) {
        val keep = keepPrivateNext
        keepPrivateNext = false
        scope.launch { deliver(LogReport.build(context, keepPrivate = keep)) }
    }
    DsCard(strings.logsReportsTitle, Icons.Filled.BugReport, vm, status = if (level == LogLevel.OFF) strings.loggingOffStatus else strings.logLinesTpl.replace("%1\$s", logs.size.toString())) {
        Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            DsGroup(strings.loggingGroup, description = strings.loggingGroupDesc) {
                EnumSegmented(
                    entries = LogLevel.entries,
                    selected = level,
                    label = { when (it) { LogLevel.OFF -> strings.off; LogLevel.SIMPLE -> strings.logLevelSimple; LogLevel.ADVANCED -> strings.logLevelAdvanced } },
                    onSelect = { choice -> vm.setLogLevel(choice); level = choice },
                )
                // Asks Kia for the car's seat configuration and logs it: a diagnostic that changes the request, so it is its own switch.
                MorphChip(
                    selected = seatProbe,
                    onClick = {
                        DiagSettings.setSeatProbe(context, !seatProbe)
                        seatProbe = !seatProbe
                    },
                    label = strings.seatConfigProbe,
                )
                DsCaption(strings.seatProbeCaption)
            }
            DsGroup(strings.sendReportGroup) {
                DsCaption(
                    if (keepPrivateNext) strings.reportIncludesPrivate
                    else strings.reportStripsPrivate,
                )
                DsActionList(actions = buildList {
                    add(UiAction(strings.saveToDownloads, emphasis = ButtonEmphasis.Confirm, onClick = {
                            withReport { text ->
                                val where = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    saveToDownloads(context, "bloo-report-${fileStamp()}.txt", text)
                                }
                                vm.reportInfo(if (where != null) strings.savedToTpl.replace("%1\$s", where) else strings.couldntSaveReport)
                            }
                        }))
                    add(UiAction(strings.copyActionReport, onClick = {
                        withReport { text ->
                            val whole = clipboard.copyText(strings.blooReport, text, leftOutTemplate = strings.clipLeftOutTpl)
                            vm.reportInfo(if (whole) strings.reportCopied else strings.reportCopiedShort)
                        }
                    }))
                    add(UiAction(strings.shareAction, onClick = {
                        withReport { text ->
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_SUBJECT, strings.blooReport)
                                putExtra(android.content.Intent.EXTRA_TEXT, text)
                            }
                            context.startActivity(android.content.Intent.createChooser(send, strings.sendTheReport))
                        }
                    }))
                })
                if (keepPrivateNext) {
                    MorphTextButton(strings.takePrivateOutAgain, onClick = { keepPrivateNext = false })
                } else {
                    MorphTextButton(strings.includePrivateDetails, onClick = { privateStep = 1 }, emphasis = ButtonEmphasis.Deny)
                }
            }
            DsGroup(strings.howToSendLogGroup) {
                LogGuideStep(1, strings.logGuideStep1)
                LogGuideStep(2, strings.logGuideStep2)
                LogGuideStep(3, strings.logGuideStep3)
                LogGuideStep(4, strings.logGuideStep4)
                DsActionList(actions = 
                    listOf(
                        UiAction(strings.openIssueWithLog, Icons.Filled.BugReport, ButtonEmphasis.Confirm) {
                            val keep = keepPrivateNext
                            keepPrivateNext = false
                            scope.launch {
                                val report = LogReport.build(context, keepPrivate = keep)
                                clipboard.copyText(strings.blooReport, report, leftOutTemplate = strings.clipLeftOutTpl)
                                openUrl(context, GitHubIssue.url(withLog = report))
                                vm.reportInfo(strings.wholeReportCopiedMsg)
                            }
                        },
                        UiAction(strings.openGithubIssue) { openUrl(context, GitHubIssue.url(withLog = null)) },
                    ),
                )
            }
            var toolsOpen by remember { mutableStateOf(false) }
            MorphTextButton(if (toolsOpen) strings.hideTools else strings.moreTools, onClick = { toolsOpen = !toolsOpen })
            ExpandVisibility(toolsOpen) {
                Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
                    DsGroup(strings.performanceGroup, description = strings.performanceGroupDesc) {
                        DsActionList(actions = buildList {
                            add(UiAction(strings.runEffectsBenchmark, emphasis = ButtonEmphasis.Confirm, onClick = {
                                    PerfMonitor.reset()
                                    com.bloo.bluelink.perf.PerfBench.pending = true
                                    AppLog.log("Effects benchmark: waiting for a car page")
                                    vm.reportInfo(strings.benchmarkWaitingHint)
                                }))
                            add(UiAction(strings.recordTrace10s, onClick = { PerfMonitor.recordTrace(context) }))
                            add(UiAction(strings.resetTimings, onClick = { PerfMonitor.reset() }))
                        })
                    }
                    DsGroup(strings.thisDevice) {
                        DebugSettingsPanel(onCopyToClipboard = { text ->
                            clipboardScope.launch { clipboard.copyText(strings.clipboardDebugLabel, LogRedactor.redact(text), leftOutTemplate = strings.clipLeftOutTpl) }
                        })
                        StatusRow(strings.onDeviceAiLabel, aiAvailability?.describe() ?: strings.checking)
                        MorphTextButton(strings.checkAgainButton, onClick = { vm.reprobeAi() })
                    }
                    DsGroup(strings.recentActivityGroup, description = strings.recentActivityDesc) {
                        if (logs.isEmpty()) {
                            DsCaption(strings.noActivityYet)
                        } else {
                            val logStyle = SecondaryTextStyle()
                            SelectionContainer {
                                androidx.compose.foundation.lazy.LazyColumn(
                                    Modifier.fillMaxWidth().heightIn(max = com.bloo.uicommon.BlooSize.DialogListMaxHeight),
                                    state = androidx.compose.foundation.lazy.rememberLazyListState(),
                                ) {
                                    items(logs.size) { i ->
                                        androidx.compose.material3.Text(logs[i], style = logStyle, fontFamily = FontFamily.Monospace)
                                    }
                                }
                            }
                        }
                        MorphTextButton(strings.clearLogButton, onClick = { vm.clearLogs() }, emphasis = ButtonEmphasis.Deny)
                    }
                }
            }
        }
    }
    // Two confirmations before a report may carry private details, and then only the next one.
    if (privateStep == 1) {
        GlassAlertDialog(
            onDismissRequest = { privateStep = 0 },
            title = strings.includePrivateTitle,
            icon = AppIcons.Warning,
            text = { DsCaption(strings.includePrivateBody) },
            buttons = { ConfirmCancelButtons(strings.continueButton, onConfirm = { privateStep = 2 }, onCancel = { privateStep = 0 }, confirmEmphasis = ButtonEmphasis.Deny, cancel = strings.cancel) },
        )
    } else if (privateStep == 2) {
        GlassAlertDialog(
            onDismissRequest = { privateStep = 0 },
            title = strings.areYouSureTitle,
            icon = AppIcons.Warning,
            text = { DsCaption(strings.areYouSureBody) },
            buttons = {
                ConfirmCancelButtons(
                    strings.includeThemButton,
                    onConfirm = { keepPrivateNext = true; privateStep = 0; AppLog.log("The next report will include private details (confirmed twice)") },
                    onCancel = { privateStep = 0 },
                    confirmEmphasis = ButtonEmphasis.Deny,
                    cancel = strings.cancel,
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
                DsCard(com.bloo.bluelink.ui.strings.LocalBlooStrings.current.creditsTitle, AppIcons.Info, vm) {
                    Column {
                        val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
                        val credits = remember(strings) {
                            listOf(
                                CreditEntry(
                                    "Coil",
                                    strings.creditCoilDesc,
                                    "https://github.com/coil-kt/coil",
                                    Icons.Filled.Image,
                                ),
                                CreditEntry(
                                    "Ddiaz Design",
                                    strings.creditCarModelDesc,
                                    "https://sketchfab.com/3d-models/2024-hyundai-ioniq-5-n-8d16325eb7974a948627b3cd77f30f52",
                                    AppIcons.DirectionsCar,
                                ),
                                CreditEntry(
                                    "Filament",
                                    strings.creditFilamentDesc,
                                    "https://github.com/google/filament",
                                    Icons.Filled.ViewInAr,
                                ),
                                CreditEntry(
                                    "Haze",
                                    strings.creditHazeDesc,
                                    "https://github.com/chrisbanes/haze",
                                    Icons.Filled.BlurOn,
                                ),
                                CreditEntry(
                                    "i5-AutoLock",
                                    strings.creditAutoLockDesc,
                                    "https://github.com/Vel-San/i5-AutoLock",
                                    AppIcons.Lock,
                                ),
                                CreditEntry(
                                    "Jetpack Compose",
                                    strings.creditComposeDesc,
                                    "https://developer.android.com/jetpack/compose",
                                    Icons.Filled.Widgets,
                                ),
                                CreditEntry(
                                    "Kotlin",
                                    strings.creditKotlinDesc,
                                    "https://kotlinlang.org",
                                    Icons.Filled.Code,
                                ),
                                CreditEntry(
                                    "kotlinx.serialization",
                                    strings.creditSerializationDesc,
                                    "https://github.com/Kotlin/kotlinx.serialization",
                                    Icons.Filled.DataObject,
                                ),
                                CreditEntry(
                                    "OkHttp",
                                    strings.creditOkHttpDesc,
                                    "https://square.github.io/okhttp",
                                    Icons.Filled.Language,
                                ),
                                CreditEntry(
                                    "ONNX Runtime",
                                    strings.creditOnnxDesc,
                                    "https://github.com/microsoft/onnxruntime",
                                    Icons.Filled.Memory,
                                ),
                                CreditEntry(
                                    "OpenStreetMap",
                                    strings.creditOsmDesc,
                                    "https://www.openstreetmap.org/copyright",
                                    Icons.Filled.Map,
                                ),
                                CreditEntry(
                                    "Shizuku",
                                    strings.creditShizukuDesc,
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
            size = com.bloo.uicommon.BadgeSize.Standard.disc,
            iconSize = com.bloo.uicommon.BadgeSize.Standard.glyph,
        )
        Column(Modifier.weight(1f)) {
            com.bloo.uicommon.TitleText(entry.name, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(com.bloo.uicommon.BlooSize.MicroGap))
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
                com.bloo.uicommon.BlooIcon(Icons.AutoMirrored.Filled.OpenInNew, size = com.bloo.uicommon.IconSize.Chip, tint = MaterialTheme.colorScheme.primary, description = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.openLinkDesc)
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

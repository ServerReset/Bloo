package com.bloo.bluelink.ui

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
 * The "Debug" card: this device's diagnostics and the activity log, one place for support
 * troubleshooting.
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
    // Newest first, here and in what Copy hands over: the latest line is the first thing seen, and the view opens on it.
    val logs = remember(logsVersion) { vm.logSnapshot().asReversed() }
    val context = androidx.compose.ui.platform.LocalContext.current
    fun copy(label: String, text: String) {
        clipboardScope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text))) }
    }
    // Save writes the whole log to a file the user picks (Downloads, Drive), ready to upload. The text is made off the main thread.
    val saveScope = androidx.compose.runtime.rememberCoroutineScope()
    val savePerformance = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) saveScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            writeLogTo(context, uri, "performance") { PerfMonitor.saveableReport() }
        }
    }
    val saveActivity = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) saveScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            writeLogTo(context, uri, "activity") { ActivityLogFile.readAll() }
        }
    }
    SettingsCard("Debug", Icons.Filled.BugReport, vm, status = "${logs.size} log lines") {
        Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            SettingsGroup("Device info") {
                DebugSettingsPanel(onCopyToClipboard = { copy("bloo debug", it) })
                // Why the AI features are or are not offered. This is a diagnostic line only: nothing AI
                // appears elsewhere unless this device reports a usable Gemini Nano.
                StatusRow("On-device AI (Gemini Nano)", aiAvailability?.describe() ?: "Checking…")
                MorphTextButton("Check again", onClick = { vm.reprobeAi() })
            }
            SettingsGroup("Logging") {
                // Off logs nothing (the default). Simple keeps the activity log. Advanced adds detailed timing and the watch's log, and slows the app.
                var level by remember { mutableStateOf(DiagSettings.level) }
                BodySmallText("Off logs nothing. Simple keeps the activity log. Advanced also keeps detailed timing and the watch's log, and slows the app while it runs.")
                EnumSegmented(
                    entries = LogLevel.entries,
                    selected = level,
                    label = { when (it) { LogLevel.OFF -> "Off"; LogLevel.SIMPLE -> "Simple"; LogLevel.ADVANCED -> "Advanced" } },
                    onSelect = { choice -> vm.setLogLevel(choice); level = choice },
                )
            }
            SettingsGroup("Performance") {
                BodySmallText("Needs Advanced logging on. The cost of every frame (composition, layout, draw, GPU), main-thread stalls with the code that was running, recompositions, garbage collection, CPU and memory, filed under what you were doing. Reset, use the app for a minute, then save the file and upload it. A trace records every method on every thread for ten seconds, for a profiler to open. The whole timeline is in the file, not only the summary.")
                ActionRow {
                    MorphTextButton(
                        "Save to Downloads",
                        onClick = {
                            saveScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                saveToDownloads(context, "bloo-performance-${fileStamp()}.txt", PerfMonitor.saveableReport())
                            }
                        },
                        emphasis = ButtonEmphasis.Confirm,
                    )
                    MorphTextButton("Save file", onClick = { savePerformance.launch("bloo-performance-${fileStamp()}.txt") })
                    MorphTextButton("Copy report", onClick = { copy("bloo performance", PerfMonitor.report()) })
                    MorphTextButton("Record 10 s trace", onClick = { PerfMonitor.recordTrace(context) })
                    MorphTextButton("Share log file", onClick = {
                        PerfFile.shareIntent(context)?.let { context.startActivity(android.content.Intent.createChooser(it, "Send the performance log")) }
                    })
                    MorphTextButton("Reset", onClick = { PerfMonitor.reset() }, emphasis = ButtonEmphasis.Deny)
                }
                var pause by remember { mutableStateOf(com.bloo.uicommon.PerfOverrides.pauseBlurOnSwipe) }
                ToggleRow(
                    "Pause glass blur during swipes",
                    checked = pause,
                    description = "A trial: while you swipe between cars, glass shows its tint without the blur, and the blur returns as the page settles. Try it, see if it looks right and swipes feel smoother. Off again when the app restarts.",
                    onChange = {
                        pause = it
                        com.bloo.bluelink.perf.PerfBench.userPause = it
                        com.bloo.uicommon.PerfOverrides.pauseBlurOnSwipe = it
                        AppLog.log("Trial: pause glass blur during swipes ${if (it) "on" else "off"}")
                    },
                )
                BodySmallText("Effects benchmark: go back to a car's page and it runs by itself, scrolling the page and swiping to the next car and back, once with everything on and once with each effect off, about two minutes. Don't touch the phone while it runs; the report saves itself to Downloads at the end.")
                ActionRow {
                    MorphTextButton(
                        "Run effects benchmark",
                        onClick = {
                            PerfMonitor.reset()
                            com.bloo.bluelink.perf.PerfBench.pending = true
                            AppLog.log("Effects benchmark: waiting for a car page")
                        },
                        emphasis = ButtonEmphasis.Confirm,
                    )
                }
            }
            SettingsGroup("Activity log") {
                BodySmallText("The newest ${logs.size} lines are shown here. Save file writes every line kept since install, to upload.")
                ActionRow {
                    MorphTextButton(
                        "Save to Downloads",
                        onClick = {
                            saveScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                saveToDownloads(context, "bloo-activity-${fileStamp()}.txt", ActivityLogFile.readAll())
                            }
                        },
                        emphasis = ButtonEmphasis.Confirm,
                    )
                    MorphTextButton("Save file", onClick = { saveActivity.launch("bloo-activity-${fileStamp()}.txt") })
                    MorphTextButton("Copy", onClick = { copy("bloo logs", logs.joinToString("\n")) })
                    MorphTextButton("Clear", onClick = { vm.clearLogs() }, emphasis = ButtonEmphasis.Deny)
                }
                // One line per row in a lazy list so only visible lines lay out; one joined text re-laid out all 500 lines on
                // every added line. Copy still hands over the whole log.
                if (logs.isEmpty()) {
                    BodySmallText("No activity yet.")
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
            }
        }
    }
}

/** "Credits" card content -- see the call site in [SettingsScreen] for context. */
@Composable
internal fun CreditsCardContent(vm: AppViewModel) {
                SettingsCard("Credits", AppIcons.Info, vm) {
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
            RevealText(entry.name, style = PrimaryTextStyle(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            BodySmallText(entry.description)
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
                RevealText(
                    entry.url.removePrefix("https://").removePrefix("http://"),
                    style = SecondaryTextStyle(),
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = TextDecoration.Underline,
                )
                Icon(
                    Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Open link",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(com.bloo.uicommon.IconSize.Chip),
                )
            }
        }
    }
}

/** A stamp for a saved file's name: sortable, and different each time. */
private fun fileStamp(): String = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())

/** Writes [text] to the file the user picked. The text is made here, on the caller's (background) thread, and the outcome is logged. */
private fun writeLogTo(context: android.content.Context, uri: android.net.Uri, what: String, text: () -> String) {
    val saved = runCatching {
        val body = text()
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(body) } ?: error("no output stream")
    }.isSuccess
    AppLog.log(if (saved) "Saved the $what log to the file you chose" else "Could not save the $what log")
}

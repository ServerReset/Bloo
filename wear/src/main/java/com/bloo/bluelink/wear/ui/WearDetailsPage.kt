package com.bloo.bluelink.wear

import androidx.compose.runtime.remember
import com.bloo.uicommon.rememberRelativeTime
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.LinearProgressIndicator
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.Text
import com.bloo.bluelink.data.WorkflowRun
import com.bloo.uicommon.AppIcons
import kotlinx.coroutines.launch

/** The watch's own update, as the details page shows it: one thing, so the page does not juggle four flows. */
internal class WearUpdateState(
    /** A newer watch build (from the watch's own check, or advertised by the phone), or null. */
    val run: WorkflowRun?,
    /** Why the last check or download failed, so the page can say instead of staying silent. */
    val error: String?,
    val downloading: Boolean,
    val progress: Float,
)

@Composable
internal fun rememberWearUpdateState(): WearUpdateState {
    val advice by WearDataLayerSync.updateAdvice.collectAsStateWithLifecycle(initialValue = null)
    val own by WearUpdateChecker.available.collectAsStateWithLifecycle(initialValue = null)
    val error by WearUpdateChecker.error.collectAsStateWithLifecycle(initialValue = null)
    val downloading by WearUpdateChecker.downloading.collectAsStateWithLifecycle(initialValue = false)
    val progress by WearUpdateChecker.progress.collectAsStateWithLifecycle(initialValue = 0f)
    val run = own ?: advice?.let { WorkflowRun(it.runNumber, htmlUrl = "", watchApkUrl = it.apkUrl) }
    return WearUpdateState(run, error, downloading, progress)
}

/**
 * One of a car's sections, a swipe left from the face. Each is a page of its own, so it has the whole round display, and every one
 * opens with a failed command's reason, the one thing the wearer came to read. A scrolling [WearListScreen] of standard items.
 */
@Composable
internal fun WearCarSection(ui: WearCarUi, update: WearUpdateState, section: CarSection) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val strings = LocalWearStrings.current
    val spec = androidx.wear.compose.material3.lazy.rememberTransformationSpec()
    // Live: "5 min ago" moves on while the page stays open.
    val updated = rememberRelativeTime(ui.car.fetchedAt)?.takeIf { it.isNotBlank() }
    // Worked out when the car or the language changes, not each time the list runs.
    val statusFacts = remember(ui.car, strings) { WearCarFacts.status(ui.car, strings = strings).toMap() }
    val careFacts = remember(ui.car, strings) { WearCarFacts.care(ui.car, strings = strings).toMap() }
    WearListScreen(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = com.bloo.uicommon.BlooSize.WearListTopPad, bottom = com.bloo.uicommon.BlooSize.WearListBottomPad),
        // The fact cards of a page belong together; the pages made of whole pebbles keep their section air.
        spacing = if (section == CarSection.STATUS || section == CarSection.CARE) com.bloo.uicommon.BlooSize.MicroGap4 else com.bloo.uicommon.BlooSize.MicroGap8,
    ) {
        ui.lastResult?.takeIf { it.vin == ui.car.vin && !it.ok }?.let { failure ->
            item(key = "failure") {
                Text(
                    wearCommandFailureText(failure.message, LocalWearStrings.current) ?: LocalWearStrings.current.commandFailedWord,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = com.bloo.uicommon.BlooSize.WearContentPadH),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }
        }
        when (section) {
            // Smart climate and every preset from the phone are what the wearer swipes to first.
            CarSection.CLIMATE -> {
                // What it is doing now, said large; the ways to start or stop it follow.
                statusFacts["Climate"]?.let { now -> item(key = "climate-now") { WearHeroCard(now, strings.groupClimate, null, spec) } }
                item(key = "climate") { WearClimatePebble(ui.repo, ui.car, ui.pending, ui.send, heading = statusFacts["Climate"] == null) }
            }
            CarSection.STATUS -> wearStatusItems(ui.car, statusFacts, strings, spec)
            CarSection.CARE -> wearCareItems(careFacts, updated, ui.stale, ui.refreshing, ui.signedIn, { ui.repo.refresh() }, strings, spec)
            CarSection.SETTINGS -> {
                update.error?.let { message ->
                    item(key = "update-error") {
                        Text(
                            message,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = com.bloo.uicommon.BlooSize.WearContentPadH),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                if (update.run != null) {
                    item(key = "update-header") { ListHeader { Text(LocalWearStrings.current.watchUpdateTitle) } }
                    if (update.downloading) {
                        item(key = "update-progress") {
                            LinearProgressIndicator(progress = { update.progress }, modifier = Modifier.fillMaxWidth())
                            Text(
                                "${LocalWearStrings.current.downloadingWord} ${(update.progress * 100).toInt()}%",
                                modifier = Modifier.fillMaxWidth().padding(top = com.bloo.uicommon.BlooSize.MicroGap6),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else {
                        item(key = "update-button") {
                            Button(
                                onClick = { scope.launch { WearUpdateChecker.downloadAndInstall(context) } },
                                label = { Text(LocalWearStrings.current.updateNowWord) },
                                icon = { Icon(AppIcons.Download, contentDescription = null) },
                            )
                        }
                    }
                }
                WearSettingsItems(ui.signedIn)
            }
        }
    }
}

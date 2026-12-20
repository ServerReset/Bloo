package com.bloo.bluelink.ui

import com.bloo.uicommon.DsResultCardColumn

import com.bloo.uicommon.DsResultCard

import com.bloo.uicommon.SearchGlassPill
import com.bloo.uicommon.DsSubtle

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton
import com.bloo.uicommon.DsButtonTone




import com.bloo.uicommon.MutedText
import com.bloo.uicommon.TitleSmallText

import com.bloo.uicommon.EnterOnce
import com.bloo.uicommon.ExpandVisibility

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.bloo.bluelink.data.VehicleCommandRunner
import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.links
import com.bloo.uicommon.ButtonIcon
import com.bloo.uicommon.SecondaryTextStyle
import kotlinx.coroutines.launch
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.content
import com.bloo.bluelink.data.AiSettingResolver
import com.bloo.bluelink.data.SettingsStore
import androidx.activity.result.contract.ActivityResultContracts

// --- The AI-answer and command-action cards shown under search results ---

/** The on-device AI's plain-language answer to the submitted query. */
@Composable
internal fun AiAnswer(state: UiState, vm: AppViewModel, submittedQuery: String, hazeState: dev.chrisbanes.haze.HazeState?) {
    LaunchedEffect(submittedQuery) {
        if (submittedQuery.isNotBlank()) {
            vm.askAi(submittedQuery)
        } else {
            vm.clearAiReply()
        }
    }
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val aiNow by vm.aiSlices.collectAsStateWithLifecycle()
    val thinking = "search" in aiNow.busy
    val reply = aiNow.reply
    ExpandVisibility(thinking || reply != null, from = Alignment.Bottom) {
        SearchGlassPill(hazeState) {
            DsResultCardColumn(AppIcons.AutoAwesome, strings.aiAnswerTitle) {
                if (reply != null) DsText(reply, role = DsTextRole.Secondary) else DsSubtle(strings.aiThinking)
            }
        }
    }
}

/** The AI's guessed command for a phrasing the deterministic parser did not recognise. */
@Composable
internal fun AiCommandProposal(
    submittedQuery: String,
    state: UiState,
    vm: AppViewModel,
    hazeState: dev.chrisbanes.haze.HazeState?,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val ctx = LocalContext.current
    var proposal by remember(submittedQuery) { mutableStateOf<Pair<String, String>?>(null) }
    var ran by remember(submittedQuery) { mutableStateOf<String?>(null) }
    var running by remember(submittedQuery) { mutableStateOf(false) }
    LaunchedEffect(submittedQuery) { proposal = vm.aiResolveCommand(submittedQuery) }
    val p = proposal
    if (p != null) {
        val car = state.vehicles.firstOrNull { it.vin == p.second }
        DsResultCard(hazeState) {
            DsResultCardColumn(AppIcons.Bolt, strings.didYouMean) {
                DsText(
                    ran ?: "${aiCommandLabel(p.first)} ${car?.name ?: strings.aiCommandFallbackName}",
                    role = DsTextRole.Secondary,
                )
                if (ran == null && car != null) {
                    val scope = rememberCoroutineScope()
                    // MorphTextButton, not a bare Button, so it morphs and fires the click haptic like every other button.
                    DsButton(
                        label = if (running) strings.aiWorking else strings.runItButton,
                        onClick = {
                            running = true
                            scope.launch {
                                val r = com.bloo.bluelink.suspendRunCatching {
                                    VehicleCommandRunner.run(ctx, car.vin, p.first, "default")
                                }.getOrNull()
                                ran = com.bloo.bluelink.ui.strings.commandFailureText(r?.message, strings) ?: strings.commandFailed
                                running = false
                                vm.refreshStatus(car)
                            }
                        },
                        enabled = !running,
                        tone = DsButtonTone.Confirm,
                    )
                }
            }
        }
    }
}

/**
 * A plain-language request that names a setting ("stop it vibrating", "use kilometres", "make the
 * text bigger") mapped to one of the app's settings -- switches, pickers and ranges -- by Gemini
 * Nano. Nothing changes until the person taps Apply.
 */
@Composable
internal fun AiSettingProposal(
    submittedQuery: String,
    state: UiState,
    appearance: SettingsStore.Appearance,
    notif: SettingsStore.NotificationPrefs,
    vm: AppViewModel,
    hazeState: dev.chrisbanes.haze.HazeState?,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val settingsModeNow by vm.settingsMode.collectAsStateWithLifecycle()
    val ctx = remember(appearance, notif, state, settingsModeNow) { SettingContext(appearance, notif, state, settingsModeNow) }
    val actions = remember(state.aiSupported, state.aiEnabled, settingsModeNow, state.shizukuAvailable, state.vehicles, appearance.customPalettes, strings) {
        availableSettingActions(state, appearance, settingsModeNow, strings)
    }
    val candidates = remember(actions, ctx) { actions.map { it.candidate(ctx) } }
    var proposal by remember(submittedQuery) { mutableStateOf<AiSettingResolver.Resolution?>(null) }
    var applied by remember(submittedQuery) { mutableStateOf(false) }
    LaunchedEffect(submittedQuery) { proposal = vm.aiResolveSetting(submittedQuery, candidates) }
    val p = proposal ?: return
    val action = actions.firstOrNull { it.id == p.id } ?: return
    val current = candidates.firstOrNull { it.id == p.id }?.current
    val already = !action.isAction && current == p.value
    val target = action.describe(p.value)
    // Location for weather needs the permission first; the card asks for it, then runs the action.
    val locationPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) { action.write(vm, p.value); applied = true } else vm.reportError(strings.locationDeniedMsg)
    }
    DsResultCard(hazeState) {
        DsResultCardColumn(AppIcons.AutoAwesome, strings.didYouMean) {
            DsText(
                when {
                    action.isAction -> action.title
                    action.text -> strings.setSettingTextTpl.replace("%1\$s", action.title).replace("%2\$s", p.value)
                    action.options.isEmpty() && action.min == null -> strings.turnSettingTpl.replace("%1\$s", action.title).replace("%2\$s", target)
                    else -> strings.setSettingToTpl.replace("%1\$s", action.title).replace("%2\$s", target)
                } + if (already && !action.isAction) strings.alreadySetSuffix else "",
                role = DsTextRole.Secondary,
            )
            if (!already) {
                DsButton(
                    label = if (applied) strings.nextDone else if (action.isAction) strings.runButton else strings.applyButton,
                    onClick = {
                        if (action.needsLocationPermission) {
                            locationPermission.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                        } else {
                            action.write(vm, p.value)
                            applied = true
                        }
                    },
                    enabled = !applied,
                    tone = DsButtonTone.Confirm,
                )
            }
        }
    }
}

/**
 * The card for a recognised command ("lock my Ioniq"): it runs via VehicleCommandRunner, the same
 * path as the rest of the app, and reports what happened. With no named car it falls back to the
 * single car, or asks which when several exist.
 */
@Composable
internal fun CommandActionResult(
    command: ParsedVehicleCommand,
    submittedQuery: String,
    state: UiState,
    vm: AppViewModel,
    hazeState: dev.chrisbanes.haze.HazeState?,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val ctx = LocalContext.current
    val targetVehicle = remember(submittedQuery, state.vehicles) { resolveCommandTarget(submittedQuery, state.vehicles) }
    var actionResult by rememberSaveable(submittedQuery) { mutableStateOf<String?>(null) }
    var actionRunning by remember(submittedQuery) { mutableStateOf(false) }
    // Saveable: the submitted query survives an activity recreation, so the 'already ran' flag must too, or
    // a car command would be sent again on every rotation or theme change.
    var commandExecuted by rememberSaveable(submittedQuery) { mutableStateOf(false) }
    LaunchedEffect(submittedQuery) {
        if (targetVehicle != null && !commandExecuted) {
            if (command.atMinute != null) {
                // A timed request (a lock or unlock at a time) is queued for its minute, not run now.
                actionResult = scheduleFromSearch(ctx, targetVehicle, command, strings)
                commandExecuted = true
            } else if (command.cmd == "open_app") {
                // Not a car command: launches the OEM companion app (as OwnerLinks does).
                val links = targetVehicle.brand.links
                openApp(ctx, listOf(links.appPackage), links.playStoreUrl)
                actionResult = strings.openingAppTpl.replace("%1\$s", links.appName)
                commandExecuted = true
            } else {
                actionRunning = true
                // Marked done BEFORE it is sent: marked after, a rotation mid-command recomposed this effect and sent the command again.
                // suspendRunCatching, not runCatching: the latter swallowed the cancellation of a screen going away.
                commandExecuted = true
                val result = com.bloo.bluelink.suspendRunCatching { VehicleCommandRunner.run(ctx, targetVehicle.vin, command.cmd, command.climateTarget) }.getOrNull()
                actionResult = com.bloo.bluelink.ui.strings.commandFailureText(result?.message, strings) ?: strings.commandFailed
                actionRunning = false
                vm.refreshStatus(targetVehicle)
            }

            // Track this command as recently used
            try {
                RecentCommandsTracker(ctx).recordUsage(command.cmd)
            } catch (e: Exception) {
                // Silently fail - tracking is not critical
            }
        }
    }
    // The parser's label is canonical matching data; the catalog title is the localized display word.
    // open_app has no catalog entry (not a car command), so its display label is localized here.
    val commandTitle = if (command.cmd == "open_app") strings.openingAppForLabel
        else commandCatalog(strings).firstOrNull { it.id == command.cmd }?.title ?: command.label
    DsResultCard(hazeState) {
        DsResultCardColumn(AppIcons.Bolt, strings.actionCardTitle) {
            DsText(
                when {
                    targetVehicle == null -> {
                        val example = state.vehicles.firstOrNull()?.name ?: strings.whichCarExample
                        strings.whichCarTpl.replace("%1\$s", commandTitle).replace("%2\$s", example)
                    }
                    actionRunning -> "$commandTitle ${targetVehicle.name}…"
                    actionResult != null -> actionResult ?: "$commandTitle ${targetVehicle.name}"
                    else -> "$commandTitle ${targetVehicle.name}"
                },
                role = DsTextRole.Secondary,
            )
        }
    }
}

/** One answer card under the search results: a glass pill like every result, eased in when it arrives. */


package com.bloo.bluelink.ui

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import com.bloo.uicommon.LocalGlassSettings

import com.bloo.bluelink.data.batteryOf
import com.bloo.bluelink.data.fuelOf

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton

import com.bloo.uicommon.GlassCardBackdrop

import com.bloo.uicommon.pebbleCardEdge
import com.bloo.uicommon.AnimatedCornerShape

import com.bloo.uicommon.ClusterButton
import com.bloo.uicommon.ButtonCluster

import com.bloo.uicommon.PebbleHeaderAction


import com.bloo.uicommon.mutedContentColor

import com.bloo.uicommon.AnimatedSwap

import com.bloo.uicommon.PebbleCloseDamping
import com.bloo.uicommon.ExpandVisibility

import com.bloo.uicommon.LocalForceExpanded

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.supportsHornLights
import com.bloo.uicommon.lowPowerBounce
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.MorphButtonLabel
import com.bloo.uicommon.ButtonTargetHeight
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.FitOrStack
import com.bloo.uicommon.PrimaryTextStyle
import com.bloo.uicommon.rememberWordWidth
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.GroupWeightProportional
import com.bloo.bluelink.data.HERO_PHOTO_SECTION
import com.bloo.uicommon.lowPowerAwareSpring

/** Hero image + gauge (expanded view). */
@Composable
internal fun CriticalContent(
    v: Vehicle,
    stateSource: State<UiState>,
    vm: AppViewModel,
    /** Rides the hero card's drag-handle slot (the "swipe to switch cars" gesture). */
    modifier: Modifier = Modifier,
    /**
     * The hero's trailing header control: the full-screen button in the grid (null on a narrow single
     * column, where the hero keeps its own expand chevron).
     */
    heroAction: PebbleHeaderAction? = null,
) {
    // Narrow derived reads, one per thing the hero draws, so unrelated UiState emissions don't
    // recompose it.
    val statusesNow by vm.statuses.collectAsStateWithLifecycle()
    val status = statusesNow[v.vin]
    val imageUrlsNow by vm.imageUrls.collectAsStateWithLifecycle()
    val imageUrl = imageUrlsNow[v.vin]
    val powerNow by vm.powertrains.collectAsStateWithLifecycle()
    val hasBattery = batteryOf(v, powerNow)
    val hasFuel = fuelOf(v, powerNow)
    val photoExpanded by remember(v.vin) {
        derivedStateOf { stateSource.value.isPebbleExpanded(v.vin, HERO_PHOTO_SECTION) }
    }
    val drivingLabel by remember(v.vin) { derivedStateOf { stateSource.value.drivingLabel(v) } }
    val metric = LocalAppearance.current.metricDistance
    // Narrow single column: the hero's own expand chevron. Grid: the full-screen button (heroAction), since several
    // cars share the window there.
    HeroHeader(
        v, status, imageUrl, hasBattery, hasFuel, vm,
        modifier = modifier,
        drivingLabel = drivingLabel, metric = metric, photoExpanded = photoExpanded,
        // The Floating photo choice, as the summary-pebble path already passes it: without this
        // the garage hero read only the cut-out default and the setting did nothing there.
        textClear = vm.textClearPhotos.collectAsStateWithLifecycle().value[v.vin],
        headerAction = heroAction,
    )
}

/**
 * The lock/unlock quick control: [PrimaryActions] with its status, in a pebble-shaped card with no
 * header or chevron.
 */
@Composable
internal fun ControlsPebble(v: Vehicle, state: UiState, vm: AppViewModel, modifier: Modifier) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    // Recent remote commands, revealed by pressing the card's background. Deliberately has no
    // visible affordance; per-car and not saved, so reopening lands on the plain lock control.
    var showHistory by remember(v.vin) { mutableStateOf(false) }
    val historyNow by vm.remoteActionHistory.collectAsStateWithLifecycle()
    val history = historyNow[v.vin].orEmpty()
    // The corner follows only its own revealed history, never LocalForceExpanded: with no body to
    // disclose it would otherwise show expanded corners while collapsed.
    val expanded = showHistory
    val corner = animateDpAsState(
        targetValue = if (expanded) com.bloo.uicommon.BlooShape.CardCorner else (com.bloo.uicommon.BlooSize.Control / 2),
        animationSpec = if (expanded) {
            lowPowerBounce(stiffness = Spring.StiffnessLow)
        } else {
            lowPowerAwareSpring(dampingRatio = PebbleCloseDamping, stiffness = Spring.StiffnessLow)
        },
        label = "controlsPebbleCorner",
    )
    val shape = remember { AnimatedCornerShape(corner) }
    Surface(
        modifier = Modifier.fillMaxWidth().then(modifier)
            .pointerInput(v.vin) { detectTapGestures { showHistory = !showHistory } }
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(
                        if (showHistory) strings.hideRecentActions else strings.showRecentActions,
                    ) { showHistory = !showHistory; true },
                )
            }
            .pebbleCardEdge(shape),
        shape = shape,
        color = Color.Transparent,
        // contentColorFor the container, as PebbleShell's cardColors does, so muted labels share
        // the same base colour.
        contentColor = contentColorFor(MaterialTheme.colorScheme.surfaceVariant),
        // Card's default 1dp elevation, which a bare Surface lacks (nothing else covers it in light
        // mode); tonal elevation stays 0 as it would be a no-op.
        shadowElevation = com.bloo.uicommon.BlooSize.Zero,
    ) {
        // The same glass fill as every PebbleShell card, as the first child so its blur is skipped while the
        // pager moves.
        Box(Modifier.fillMaxWidth()) {
        GlassCardBackdrop(shape, MaterialTheme.colorScheme.surfaceVariant, ultra = LocalGlassSettings.current.ultraGlass)
        Column(Modifier.fillMaxWidth()) {
            // Asymmetric padding matches pebble header alignment. Height lives here, not on the
            // Surface, so the pebble keeps its resting silhouette; heightIn(min) lets it grow with
            // large accessibility fonts.
            // Centred: the card's least height must never leave the space all on one side.
            Box(Modifier.fillMaxWidth().heightIn(min = com.bloo.uicommon.BlooSize.Control).padding(start = GapGroup, end = GapHairline), contentAlignment = Alignment.Center) {
                // The hairline step + this Box's gap step == PebbleContentInset, lining the lock icon up with every other pebble's header icon.
                PrimaryActions(v, state, vm, contentPadding = PaddingValues(start = com.bloo.uicommon.GapGroup - GapGroup, end = GapRow))
            }
            // Gated on the toggle alone: RemoteActionsInline draws its own empty state, and a
            // silent no-op reads as a missing gesture.
            ExpandVisibility(showHistory) {
                RemoteActionsInline(history)
            }
        }
        }
    }
}

/**
 * The lock/unlock control plus brand-conditional Flash-lights/Horn icon actions, shared by
 * every quick-action surface; each passes its own [contentPadding] to match its inset convention.
 * A three-member [ButtonCluster] like a hero header control, with the lock state as its title.
 */
@Composable
internal fun PrimaryActions(
    v: Vehicle,
    state: UiState,
    vm: AppViewModel,
    contentPadding: PaddingValues = PaddingValues(start = com.bloo.uicommon.BlooSize.PebbleActionsStartPad, end = GapRow),
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val status = vm.statuses.collectAsStateWithLifecycle().value[v.vin]
    val locked = status?.doorLock
    val pendingNow by vm.pending.collectAsStateWithLifecycle()
    val pending = pendingNow.isPending(v.vin, "doors")
    val hlPending = pendingNow.isPending(v.vin, "hornLights")
    val awaitingCar by vm.awaitingCar.collectAsStateWithLifecycle()
    val haptics = LocalHaptics.current
    val scheme = MaterialTheme.colorScheme
    // The lock button highlights while UNLOCKED, so the "Lock" action draws the eye; the state line
    // reads red then too. Locked is the calm default.
    val highlighted = locked == false
    val stateText = when {
        pending -> strings.sendingLabel
        // Localized at this layer; the shared helper also serves widget/watch in canonical English.
        else -> (when (locked) { true -> strings.locked; false -> strings.unlocked; null -> null }) ?: strings.unknownState
    }
    val stateColor = when {
        locked == false -> scheme.error
        else -> mutedContentColor()
    }
    // This account was found unable to lock or unlock the car remotely: the button is greyed, with why under it.
    val noRemoteLock = v.vin in state.remoteLockUnavailable
    // On a window a few words wide the state's name goes (the button says which way the lock is) and the buttons take the card,
    // spaced the same on every side.
    val narrow = com.bloo.uicommon.roomForTextIsNarrow()
    androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth()) {
    // The status beside its buttons, or above them when the row is too narrow to keep the state word whole.
    val stateWidth = rememberWordWidth(stateText, PrimaryTextStyle().copy(fontWeight = FontWeight.Bold))
    FitOrStack(
        // No room is held for a name that is not drawn, or the buttons sat off to one side.
        startMin = if (narrow) com.bloo.uicommon.BlooSize.Zero else com.bloo.uicommon.IconSize.Feature + GapRow + stateWidth,
        modifier = Modifier.fillMaxWidth().padding(if (narrow) PaddingValues(start = com.bloo.uicommon.BlooSize.Zero, end = GapGroup - com.bloo.uicommon.GapHairline, top = GapRow, bottom = GapRow) else contentPadding)
            // heightIn(min): the status and button text outgrow ControlHeight at large font sizes.
            .heightIn(min = if (narrow) ButtonTargetHeight else com.bloo.uicommon.BlooSize.Control),
        endMin = if (v.supportsHornLights) com.bloo.uicommon.BlooSize.ClusterCompactMinWidth else ButtonTargetHeight,
        gap = if (narrow) com.bloo.uicommon.BlooSize.Zero else GapGroup,
        centerStacked = true,
        stackedSpacing = GapGroup,
        start = {
        // The lock state, as this control's own title -- the same slot a pebble header gives its
        // name. Icon + word, side by side.
        if (!narrow) Row(
            // Its own height: stacked, the gaps above and below it are the card's, the same as under the buttons.
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GapRow),
        ) {
            if (pending) {
                LoadingIndicator(Modifier.size(com.bloo.uicommon.BlooSize.LoadingIndicator))
            } else {
                com.bloo.uicommon.BlooIcon(if (locked == true) AppIcons.Lock else Icons.Filled.LockOpen, size = com.bloo.uicommon.IconSize.Feature, tint = stateColor)
            }
            AnimatedSwap(stateText, label = "lockStateText") { text ->
                com.bloo.uicommon.TitleText(text,
                    color = stateColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        },
        end = {
        // The control: a three-button connected cluster, the hero header's own silhouette.
        val mainSource = remember { MutableInteractionSource() }
        val lockContent: @Composable RowScope.() -> Unit = {
            Box(contentAlignment = Alignment.Center) {
                val buttonIcon = if (locked == true) Icons.Filled.LockOpen else AppIcons.Lock
                val action = if (locked == true) strings.unlockAction else strings.lockAction
                if (narrow) {
                    // A symbol like its two neighbours, so the three are one size; the action is still its spoken name.
                    MorphButtonLabel(buttonIcon, "", pending)
                    Box(Modifier.size(com.bloo.uicommon.BlooSize.Zero).semantics { contentDescription = action })
                } else {
                    MorphButtonLabel(buttonIcon, action, pending)
                    // Reserves the width of the longer label so the button doesn't jump on the flip.
                    Box(Modifier.alpha(0f)) { MorphButtonLabel(AppIcons.Lock, strings.unlockAction, false) }
                }
            }
        }
        ButtonCluster(
            buttons = buildList {
                if (v.supportsHornLights) {
                    add(
                        ClusterButton(
                            onClick = { vm.flashLights(v) },
                            enabled = !hlPending,
                            contentPadding = PaddingValues(com.bloo.uicommon.BlooSize.Zero),
                            weight = if (narrow) 1f else 0f,
                        ) { com.bloo.uicommon.BlooIcon(AppIcons.Flash, size = com.bloo.uicommon.IconSize.Feature, description = strings.flashLightsDesc) },
                    )
                    add(
                        ClusterButton(
                            onClick = { vm.hornAndLights(v) },
                            enabled = !hlPending,
                            contentPadding = PaddingValues(com.bloo.uicommon.BlooSize.Zero),
                            weight = if (narrow) 1f else 0f,
                        ) { com.bloo.uicommon.BlooIcon(Icons.Filled.Campaign, size = com.bloo.uicommon.IconSize.Feature, description = strings.hornLightsDesc) },
                    )
                }
                add(
                    ClusterButton(
                        onClick = { haptics?.heavy(); if (locked == true) vm.unlock(v) else vm.lock(v) },
                        onClickHaptic = { haptics?.heavy() },
                        // Frosted, like every disabled control, until the car confirms the lock or unlock, not just until the request left the phone.
                        enabled = !noRemoteLock && !pending && "${v.vin}:doors" !in awaitingCar,
                        active = highlighted,
                        activeContainerColor = scheme.primary,
                        activeContentColor = scheme.onPrimary,
                        interactionSource = mainSource,
                        weight = if (narrow) 1f else GroupWeightProportional,
                        contentPadding = if (narrow) PaddingValues(com.bloo.uicommon.BlooSize.Zero) else null,
                    ) { lockContent() },
                )
            },
            // The same target height as the hero header control and every other button.
            modifier = Modifier
                .then(if (narrow) Modifier.fillMaxWidth().semantics { stateDescription = stateText } else Modifier)
                .heightIn(min = ButtonTargetHeight)
                .testTag(PrimaryActionsClusterTag),
            horizontalAlignment = Alignment.CenterHorizontally,
        )
        },
    )
    ExpandVisibility(noRemoteLock) {
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxWidth().padding(start = contentPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr), end = GapGroup, bottom = GapRow),
            verticalArrangement = Arrangement.spacedBy(GapHairline),
        ) {
            DsText(strings.remoteLockUnavailableCaption, role = DsTextRole.Muted)
            DsButton(strings.tryAgainButton, onClick = { vm.retryRemoteLock(v.vin) })
        }
    }
    }
}

/** The lock control's button cluster, for the instrumented height test. */
internal const val PrimaryActionsClusterTag = "primaryActionsCluster"

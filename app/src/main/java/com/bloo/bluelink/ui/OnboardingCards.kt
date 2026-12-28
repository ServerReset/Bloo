package com.bloo.bluelink.ui

import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.DsActionList
import com.bloo.uicommon.GlassCardBackdrop

import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.GlassSurface

import com.bloo.uicommon.PebbleShell




import com.bloo.uicommon.PopVisible

import com.bloo.uicommon.UiAction
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapPage
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.content
import androidx.compose.foundation.shape.RoundedCornerShape
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.ExpressiveShapes

/** What an onboarding card's header says: the same icon / title / summary a pebble carries. */
internal data class OnboardingCardSpec(val icon: ImageVector, val title: String, val summary: String)

internal fun onboardingCardSpec(kind: OnboardingStepKind, carName: String?, newCar: Boolean = false, strings: com.bloo.bluelink.ui.strings.BlooStrings = com.bloo.bluelink.ui.strings.StringsEn): OnboardingCardSpec = when (kind) {
    OnboardingStepKind.LANGUAGE -> OnboardingCardSpec(
        Icons.Filled.Language, strings.languageTitle,
        strings.welcomeSubtitle,
    )
    OnboardingStepKind.FEATURE_LIVE -> OnboardingCardSpec(
        AppIcons.Bolt, strings.tipLiveStatusTitle,
        strings.tipLiveStatusDesc,
    )
    OnboardingStepKind.FEATURE_CLIMATE -> OnboardingCardSpec(
        Icons.Filled.Thermostat, strings.tipClimateTitle,
        strings.tipClimateDesc,
    )
    OnboardingStepKind.FEATURE_LOCK -> OnboardingCardSpec(
        AppIcons.Lock, strings.tipLockTitle,
        strings.tipLockDesc,
    )
    OnboardingStepKind.FEATURE_FIND -> OnboardingCardSpec(
        Icons.Filled.Map, strings.tipFindTitle,
        strings.tipFindDesc,
    )
    OnboardingStepKind.FEATURE_WIDGETS -> OnboardingCardSpec(
        Icons.Filled.Widgets, strings.tipWidgetsTitle,
        strings.tipWidgetsDesc,
    )
    OnboardingStepKind.FEATURE_CARS -> OnboardingCardSpec(
        Icons.Filled.SwapHoriz, strings.tipCarsTitle,
        strings.tipCarsDesc,
    )
    OnboardingStepKind.RESTORE -> OnboardingCardSpec(
        Icons.Filled.CloudSync, strings.restoreCardTitle,
        strings.restoreCardSummary,
    )
    OnboardingStepKind.SETUP -> OnboardingCardSpec(
        Icons.Filled.Tune, strings.setupCardTitle,
        strings.setupCardSummary,
    )
    OnboardingStepKind.LOOK -> OnboardingCardSpec(
        Icons.Filled.Palette, strings.lookCardTitle,
        strings.lookCardSummary,
    )
    OnboardingStepKind.ALERTS -> OnboardingCardSpec(
        Icons.Filled.Notifications, strings.alertsCardTitle,
        strings.alertsCardSummary,
    )
    OnboardingStepKind.WATCH -> OnboardingCardSpec(
        Icons.Filled.Watch, strings.watchCardTitle,
        strings.watchCardSummary,
    )
    OnboardingStepKind.CAR_POWERTRAIN -> OnboardingCardSpec(
        // Every car card is titled "Car: aspect", the new-car case included; the friendliness lives in the summary.
        AppIcons.DirectionsCar, "${carName ?: strings.yourCar}${strings.powertrainSuffix}",
        if (newCar) strings.powertrainSummaryNew else strings.powertrainSummary,
    )
    OnboardingStepKind.CAR_SURROUND -> OnboardingCardSpec(
        AppIcons.DirectionsCar, "${carName ?: strings.yourCar}${strings.surroundSuffix}",
        strings.surroundSummary,
    )
    OnboardingStepKind.CAR_CLIMATE -> OnboardingCardSpec(
        Icons.Filled.AcUnit, "${carName ?: strings.yourCar}${strings.climateSuffix}",
        strings.climateSummary,
    )
    OnboardingStepKind.AUTOLOCK -> OnboardingCardSpec(
        AppIcons.Lock, strings.autolockForTpl.replace("%1\$s", carName ?: strings.yourCar),
        strings.autolockGroupDescTpl.replace("%1\$s", carName ?: strings.yourCar),
    )
    OnboardingStepKind.TIPS -> OnboardingCardSpec(
        Icons.Filled.TouchApp, strings.tipsCardTitle,
        strings.tipsCardSummary,
    )
    OnboardingStepKind.FEATURES -> OnboardingCardSpec(
        AppIcons.AutoAwesome, strings.featuresCardTitle,
        strings.featuresCardSummary,
    )
}

/** The accent a step glows with, so the bar changes colour as you move through the deck. */
@Composable
internal fun onboardingAccent(kind: OnboardingStepKind): Color {
    val scheme = MaterialTheme.colorScheme
    return when (kind) {
        OnboardingStepKind.LANGUAGE, OnboardingStepKind.SETUP, OnboardingStepKind.FEATURES -> scheme.primary
        OnboardingStepKind.RESTORE, OnboardingStepKind.CAR_POWERTRAIN,
        OnboardingStepKind.CAR_SURROUND, OnboardingStepKind.CAR_CLIMATE,
        OnboardingStepKind.AUTOLOCK -> scheme.tertiary
        OnboardingStepKind.FEATURE_LIVE, OnboardingStepKind.FEATURE_CLIMATE, OnboardingStepKind.FEATURE_LOCK,
        OnboardingStepKind.FEATURE_FIND, OnboardingStepKind.FEATURE_WIDGETS, OnboardingStepKind.FEATURE_CARS,
        OnboardingStepKind.LOOK, OnboardingStepKind.TIPS, OnboardingStepKind.ALERTS, OnboardingStepKind.WATCH -> scheme.secondary
    }
}

/**
 * A child that pops in shortly after its host, later the further down the list it sits, so a card
 * arrives as a little cascade rather than all at once.
 */
@Composable
internal fun OnboardingStagger(index: Int, content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val motion = com.bloo.uicommon.BlooMotion.current
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(motion.staggerDelay(index))
        visible = true
    }
    PopVisible(visible = visible) { content() }
}

/**
 * One onboarding step as the app's standard card: the same [PebbleShell] the garage and Settings
 * use, pinned open and non-collapsible, with the step's icon, title and summary in the header and
 * the step's own content in the body. No bespoke hero, no collapsing.
 */
@Composable
internal fun OnboardingStepCard(spec: OnboardingCardSpec, content: @Composable () -> Unit) {
    PebbleShell(
        expanded = true,
        onToggle = {},
        icon = spec.icon,
        title = spec.title,
        // No summary here: the shell's summary is a single-line readout, and a step's description is
        // a sentence that must wrap. It leads the body instead.
        forceExpanded = true,
        canToggle = false,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        glassBackdrop = { shape, tint -> GlassCardBackdrop(shape, tint, ultra = com.bloo.uicommon.LocalGlassSettings.current.ultraGlass) },
        contentGap = GapGroup,
    ) {
        DsText(spec.summary, role = DsTextRole.Muted, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

/**
 * The onboarding's progress and navigation, together on one liquid-glass bar at the bottom of the
 * screen. A segment per step across the top, then Back/Next, then the reason Next is disabled (if
 * it is). The deck swipes the whole way; the bar is the button alternative, and its segments
 * jump (the caller applies the setup gate).
 */
@Composable
internal fun OnboardingBottomBar(
    current: Int,
    total: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)?,
    onNext: () -> Unit,
    nextLabel: String,
    nextIcon: ImageVector,
    nextEnabled: Boolean,
    hint: String?,
    hazeState: HazeState? = null,
    /** Tap a progress segment to jump there (the caller applies the setup gate); null = display only. */
    onSegmentTap: ((Int) -> Unit)? = null,
    /** Spoken names for the segments, from the step card titles. */
    segmentDescriptions: List<String> = emptyList(),
) {
    GlassSurface(
        // Match the step cards it sits under (PebbleShell's expanded corner), not the dialog radius.
        shape = ExpressiveShapes.large,
        hazeState = hazeState,
        modifier = modifier.fillMaxWidth().padding(horizontal = GapPage, vertical = GapGroup),
    ) {
        Column(Modifier.fillMaxWidth().padding(GapGroup), verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GapHairline)) {
                repeat(total.coerceAtLeast(1)) { i ->
                    Box(
                        Modifier.weight(1f).height(com.bloo.uicommon.BlooSize.ProgressSegmentHit)
                            .then(
                                if (onSegmentTap != null) {
                                    Modifier.clickable(role = Role.Tab, onClickLabel = segmentDescriptions.getOrNull(i), onClick = { onSegmentTap(i) })
                                        .semantics { selected = i == current }
                                } else Modifier,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(com.bloo.uicommon.BlooSize.ProgressSegment).clip(CircleShape)
                                .background(
                                    if (i <= current) accent
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = com.bloo.uicommon.BlooAlpha.Track),
                                ),
                        )
                    }
                }
            }
            val back = onBack?.let { UiAction(com.bloo.bluelink.ui.strings.LocalBlooStrings.current.backWord, onClick = it) }
            val next = UiAction(nextLabel, nextIcon, ButtonEmphasis.Confirm, enabled = nextEnabled, onClick = onNext)
            // Where height is what runs out (large text, a zoomed or cover screen), Back and Next share a row, so the card keeps the room.
            if (back != null && com.bloo.uicommon.roomForTextIsNarrow()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GapRow, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    // An arrow says "back" in the width a word would be cut off in.
                    com.bloo.uicommon.MorphIconButton(onClick = back.onClick, description = back.label, filled = true) {
                        com.bloo.uicommon.BlooIcon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack)
                    }
                    com.bloo.uicommon.MorphIconButton(onClick = next.onClick, description = next.label, enabled = next.enabled, emphasis = ButtonEmphasis.Confirm, filled = true) {
                        com.bloo.uicommon.BlooIcon(if (next.enabled) androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowForward else next.icon ?: nextIcon)
                    }
                }
            } else {
                DsActionList(actions = listOfNotNull(back, next))
            }
            hint?.let { DsCaption(it) }
        }
    }
}

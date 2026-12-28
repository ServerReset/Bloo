package com.bloo.bluelink.ui

import com.bloo.uicommon.liftedGlass
import com.bloo.uicommon.UpdateBadgedCard
import com.bloo.uicommon.DsCaption

import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.SETTINGS_CARD_VIN
import com.bloo.bluelink.data.SettingsPseudoVehicle

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.RollingNumber
import com.bloo.uicommon.MorphExpandButton

import com.bloo.uicommon.StaggeredRevealColumn




import com.bloo.uicommon.liquidRim

import com.bloo.uicommon.TitleSmallText

import com.bloo.uicommon.AnimatedSwap

import com.bloo.uicommon.expandEnterSized
import com.bloo.uicommon.expandExitSized

/**
 * Settings' screen-header cluster: the mode-stagger helpers, the StatusHeaderRow badge and the
 * SettingsHeaderRow title row.
 */

import com.bloo.bluelink.update.UpdateRuntime
import com.bloo.uicommon.MorphButtonLabel
import com.bloo.uicommon.container
import com.bloo.uicommon.content
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.collapsedSections
import com.bloo.uicommon.IconBadge
import com.bloo.uicommon.IconBadgeContainer
import kotlinx.coroutines.delay
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapSection
import com.bloo.bluelink.BuildConfig
import com.bloo.uicommon.ExpressiveShapes

/**
 * Delays an advanced-only card's entrance by `index * STAGGER_STEP_MS` once [advanced] flips true, so
 * Advanced mode cascades card by card. These are separate [AnimatedVisibility]s scattered through the
 * screen, not one Layout a [StaggeredRevealColumn]-style cascade could run over.
 */
internal const val STAGGER_STEP_MS = 45L

/**
 * How many advanced-only cards Settings staggers in as whole grid items. Nested advanced blocks
 * drive themselves through [staggeredAdvancedVisible] with their own index and are not counted.
 */
internal const val ADVANCED_CARD_COUNT = 2

/**
 * The same staggered reveal as [staggeredAdvancedVisible] for ALL advanced cards, hoisted out of
 * the lazy list's item content into the screen's composition.
 */
@Composable
internal fun rememberAdvancedVisibility(advanced: Boolean, count: Int): List<Boolean> {
    val visible = remember { mutableStateListOf(*Array(count) { false }) }
    LaunchedEffect(advanced) {
        if (advanced) {
            // Cumulative delay equals the per-card index * STAGGER_STEP_MS.
            repeat(count) { i -> delay(STAGGER_STEP_MS); visible[i] = true }
        } else {
            // Immediate, never staggered: hiding in sequence reads as a bug, revealing in sequence as deliberate.
            repeat(count) { i -> visible[i] = false }
        }
    }
    return visible
}

/**
 * A transition state that follows [visible] both ways, unlike [rememberAppearedState], which only goes
 * false -> true, so its `exit` spec would never run.
 */
@Composable
internal fun rememberGridItemVisibility(visible: Boolean): MutableTransitionState<Boolean> {
    val transition = remember { MutableTransitionState(visible) }
    LaunchedEffect(visible) { transition.targetState = visible }
    return transition
}

@Composable
internal fun staggeredAdvancedVisible(advanced: Boolean, index: Int): Boolean {
    var visible by remember { mutableStateOf(advanced) }
    LaunchedEffect(advanced) {
        if (advanced) {
            delay(index * STAGGER_STEP_MS)
            visible = true
        } else {
            visible = false
        }
    }
    return visible
}

/**
 * The tonal icon badge, bold title and colour-coded status line at the top of several SettingsCard
 * bodies, giving an at-a-glance read of the card's state. [icon], [tint] and [status] animate on
 * change, matching PebbleShell's header summary.
 */
@Composable
internal fun StatusHeaderRow(icon: ImageVector, tint: Color, title: String, status: String) {
    val animTint by androidx.compose.animation.animateColorAsState(tint, label = "statusHeaderTint")
    // The standard badge container; only the glyph inside it animates between icons.
    val badge: @Composable () -> Unit = {
        IconBadgeContainer(containerColor = animTint.copy(alpha = com.bloo.uicommon.BlooAlpha.BadgeFill)) {
            AnimatedContent(targetState = icon, label = "statusHeaderIcon") { i ->
                com.bloo.uicommon.BlooIcon(i, size = com.bloo.uicommon.IconSize.Feature, tint = animTint)
            }
        }
    }
    val words: @Composable () -> Unit = {
        Column {
            TitleSmallText(title)
            AnimatedSwap(status, label = "statusHeaderText") { s ->
                DsText(s, role = DsTextRole.Secondary, color = animTint, weight = FontWeight.Medium)
            }
        }
    }
    // Beside the badge on a window a few words wide, a long word broke mid-letter.
    if (com.bloo.uicommon.roomForTextIsNarrow()) {
        Column { badge(); words() }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            badge()
            Spacer(Modifier.width(GapGroup))
            words()
        }
    }
}

/**
 * Settings' page-top hero card: the app's identity (name, version/build, update status) in the same
 * hero language as the garage's photo hero. Also the one home for updates.
 */
@Composable
internal fun SettingsHeroCard(state: UiState, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val number = vm.currentBuildNumber
    val carCount = state.vehicles.size
    // Same collapse store every SettingsCard persists through, under the "Updates" key.
    val collapsed by vm.collapsedSections.collectAsStateWithLifecycle()
    val expanded = "$SETTINGS_CARD_VIN:Updates" !in collapsed
    val context = LocalContext.current
    val appearance = LocalAppearance.current
    UpdateBadgedCard(visible = state.updateOffered(), modifier = Modifier.fillMaxWidth()) {
    Surface(
        // The same edge as every card below it (the liquid rim), so the page reads as one set; it was the one card without one.
        modifier = Modifier.fillMaxWidth().semantics { heading() }.liquidRim(ExpressiveShapes.large),
        // The garage hero's own corner, so Settings' hero matches the car's.
        shape = ExpressiveShapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.liftedGlass(),
    ) {
        // The same inset as the cards below it, so their icons and buttons line up down the page.
        Column(Modifier.padding(GapSection)) {
            // The chip's compactness is handled by MorphButtonLabel.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(
                    AppIcons.Settings,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    size = com.bloo.uicommon.BadgeSize.Hero.disc,
                    iconSize = com.bloo.uicommon.BadgeSize.Hero.glyph,
                )
                Spacer(Modifier.width(GapGroup))
                Column(Modifier.weight(1f)) {
                    com.bloo.uicommon.TitleText("Bloo", maxLines = 1, softWrap = false)
                    DsText(
                        if (carCount == 0) strings.noCarsYetHeader
                        else strings.carCountTpl.replace("%1\$s", carCount.toString()).replace("%2\$s", if (carCount == 1) "" else "s"),
                        role = DsTextRole.Muted,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // Only the GitHub build updates itself. The Play build updates through Play, so it has no updates control here.
                if (UpdateRuntime.usesGitHub(LocalContext.current)) {
                    MorphExpandButton(
                        expanded = expanded,
                        onToggle = { vm.togglePebble(SettingsPseudoVehicle, "Updates") },
                    )
                }
            }
            Spacer(Modifier.height(GapSection))
            // The build number is the app's real version (versionName stays "0.1"), so it carries
            // the hero stat like a car's charge % or range, with the full label as caption.
            val headline = state.updateAvailable?.takeIf { !state.updateTileDismissed }
            if (headline != null) {
                // Update waiting: the version jump IS the headline (2463 to 2464), not a second
                // line below it.
                UpdateDeltaHero(vm.currentBuildNumber, headline.run.runNumber)
            } else Row(verticalAlignment = Alignment.Bottom) {
                RollingNumber(
                    text = if (number > 0) "$number" else "dev",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(GapGroup))
                DsCaption(BuildConfig.BUILD_BRANCH.takeIf { it.isNotBlank() } ?: "this build", modifier = Modifier.padding(bottom = GapRow))
            }
            AnimatedVisibility(visible = expanded, enter = expandEnterSized(), exit = expandExitSized(fade = false)) {
                Column {
                    Spacer(Modifier.height(GapGroup))
                    // One update body for both tracks: the Play copy and the GitHub build differ in what they offer, not in layout.
                    UpdatePanel(state, vm)
                }
            }
        }
    }
    }
}

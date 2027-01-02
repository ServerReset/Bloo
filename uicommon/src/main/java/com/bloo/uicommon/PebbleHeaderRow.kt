package com.bloo.uicommon




/** The pebble header row, split out of PebbleShell.kt. */

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight

/**
 * The pebble's header row: glyph, title, summary, and at the far end the split action button or the
 * chevron.
 */
/** Up to this long a card's status is kept on one line where its button can make room. */
private const val ShortSummaryChars = 24

@Composable
fun PebbleHeaderRow(
    icon: ImageVector,
    title: String,
    summary: String?,
    expanded: Boolean,
    forceExpanded: Boolean,
    canToggle: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier,
    titleColor: Color,
    growTitleOnExpand: Boolean,
    titleTrailing: (@Composable () -> Unit)?,
    titleTrailingAtEnd: Boolean,
    headerContent: (@Composable () -> Unit)?,
    headerAction: PebbleHeaderAction?,
    onMeasured: (heightPx: Int) -> Unit,
    onChevronPressChange: (Boolean) -> Unit,
    /** A floating card: the icon is the chevron's height and the title a size up. */
    largeHeader: Boolean = false,
) {
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    // Header: tap toggles, long-press drags to reorder; the action button and chevron handle their own clicks.
    Row(
        Modifier.fillMaxWidth()
            // Feeds collapsedCorner: this row's height is the stable collapsed card height.
            .onSizeChanged { onMeasured(it.height) }
            .then(
                if (forceExpanded || !canToggle) Modifier
                else Modifier
                    // A screen reader says whether the pebble is open, and what a tap will do.
                    .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
                    .clickable(onClickLabel = if (expanded) "Collapse" else "Expand", role = Role.Button) {
                        if (expanded) haptics?.tick() else haptics?.click()
                        onToggle()
                    },
            )
            .then(modifier)
            .heightIn(min = BlooSize.Control)
            // Asymmetric padding: the content inset left, one group step right.
            .padding(start = GapGroup, end = GapGroup, top = GapRow, bottom = GapRow),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val narrow = roomForTextIsNarrow()
        if (narrow && canToggle && headerAction != null && summary != null) {
            // Very large text or a tiny window: one short row. The icon stands for the card's name with its status beside it, and
            // the action is its symbol at the end; where a short status would not fit on one line there, the buttons go below it.
            val statusStyle = SecondaryTextStyle().copy(fontWeight = FontWeight.Medium)
            val statusWidth = if (summary.length <= ShortSummaryChars) rememberLineWidth(summary, statusStyle) else rememberWordWidth(summary, statusStyle)
            FitOrStack(
                startMin = com.bloo.uicommon.IconSize.Feature + GapRow + statusWidth,
                modifier = Modifier.weight(1f).semantics(mergeDescendants = false) { contentDescription = title },
                centerStacked = true,
                stackedSpacing = GapRow,
                start = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                        com.bloo.uicommon.BlooIcon(icon, size = com.bloo.uicommon.IconSize.Feature, tint = titleColor.takeOrElse { LocalContentColor.current })
                        Column(Modifier.weight(1f)) {
                            RollingNumber(
                                summary,
                                style = SecondaryTextStyle(),
                                fontWeight = FontWeight.Medium,
                                color = mutedContentColor(),
                                maxLines = 3,
                            )
                            headerContent?.invoke()
                        }
                    }
                },
                end = {
                    if (!forceExpanded) {
                        SplitExpandButton(
                            action = headerAction.copy(label = "", contentDescription = headerAction.contentDescription ?: headerAction.label),
                            expanded = expanded, onToggle = onToggle, canToggle = canToggle, onChevronPressChange = onChevronPressChange,
                        )
                    }
                },
            )
            return@Row
        }
        // Set by the title and controls below: stacked, the icon lines up with the name rather than floating between the two rows.
        var stacked by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        // Tinted with [titleColor]; takeOrElse because Unspecified would draw an untinted raw vector.
        // A floating card has no icon; icon and gap ease out with the title's size change so the name glides over.
        val iconT by animateFloatAsState(
            // Nor on a window a few words wide: the name needs the icon's width more than the card needs the picture.
            targetValue = if (largeHeader || narrow) 0f else 1f,
            animationSpec = lowPowerCalm(Spring.StiffnessLow),
            label = "pebbleHeaderIcon",
        )
        Box(
            Modifier.align(if (stacked) Alignment.Top else Alignment.CenterVertically).padding(top = if (stacked) GapRow else BlooSize.Zero)
                .width(BlooSize.HeaderIconSlot * iconT).height(BlooSize.HeaderIconSlot).clipToBounds(),
            contentAlignment = Alignment.Center,
        ) {
            com.bloo.uicommon.BlooIcon(icon, modifier = Modifier.size(com.bloo.uicommon.IconSize.Row).graphicsLayer { alpha = iconT }, size = com.bloo.uicommon.IconSize.Standard, tint = titleColor.takeOrElse { LocalContentColor.current })
        }
        // ButtonIconGap: the standard icon-then-label gap, eased with the icon.
        Spacer(Modifier.width(ButtonIconGap * iconT))
        // Title and summary beside the controls, or above them when a narrow card or large text would break a word.
        // The style PebbleTitleRow draws the name in.
        val titleStyle = when {
            largeHeader -> MaterialTheme.typography.headlineLarge
            growTitleOnExpand -> MaterialTheme.typography.titleMedium
            else -> PrimaryTextStyle()
        }
        // A short status ("Plugged in · idle") reads as one line or not at all beside the controls: where it can't, they go below.
        val shortLine = summary?.takeIf { it.length <= ShortSummaryChars }?.let { rememberLineWidth(it, SecondaryTextStyle().copy(fontWeight = FontWeight.Medium)) } ?: BlooSize.Zero
        val wordWidth = maxOf(
            rememberTwoLineWidth(title, titleStyle.copy(fontWeight = FontWeight.Bold)),
            summary?.let { rememberTwoLineWidth(it, SecondaryTextStyle().copy(fontWeight = FontWeight.Medium)) } ?: BlooSize.Zero,
        )
        // Given up first: the action's word, which its symbol can stand for, before a short name or status breaks.
        val phraseWidth = maxOf(
            rememberPhraseWidth(title, titleStyle.copy(fontWeight = FontWeight.Bold)),
            summary?.let { rememberPhraseWidth(it, SecondaryTextStyle().copy(fontWeight = FontWeight.Medium)) } ?: BlooSize.Zero,
        )
        // The controls at their smallest (icons only) behind the gap that separates them.
        // A compacted button is a circle, give or take a hair.
        val button = ButtonTargetHeight + GapHairline
        val controls = (if (headerAction != null && canToggle) button * 2 + BlooSize.SplitSeam else button)
        FitOrStack(startMin = maxOf(wordWidth, shortLine), startWant = maxOf(phraseWidth, shortLine), endMin = GapGroup + controls, modifier = Modifier.weight(1f), centerStacked = true, stackedSpacing = GapRow, onStacked = { stacked = it }, start = {
        Column(Modifier.fillMaxWidth()) {
            PebbleTitleRow(
                title = title, expanded = expanded, growTitleOnExpand = growTitleOnExpand, titleColor = titleColor,
                largeTitle = largeHeader,
                titleTrailing = titleTrailing, titleTrailingAtEnd = titleTrailingAtEnd,
            )
            if (summary != null) {
                RollingNumber(
                    summary,
                    style = SecondaryTextStyle(),
                    fontWeight = FontWeight.Medium,
                    color = mutedContentColor(),
                    // A narrow card wraps between words rather than cutting the line.
                    maxLines = 2,
                )
            }
            headerContent?.invoke()
        }
        }, end = {
        // AnimatedVisibility wraps the gap and control together so the trailing area slides/fades
        // as one unit when a single-setting pebble loses its chevron (inlineSettingInSimpleMode).
        // On the theme's expressive effects motion, like the other shared transitions.
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        val effectsSize = MaterialTheme.motionScheme.defaultEffectsSpec<androidx.compose.ui.unit.IntSize>()
        AnimatedVisibility(
            visible = !forceExpanded && (headerAction != null || canToggle),
            enter = fadeIn(effects) + expandHorizontally(effectsSize),
            exit = fadeOut(effects) + shrinkHorizontally(effectsSize),
        ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
        // Gap between the weighted text column and the trailing control.
        Spacer(Modifier.width(GapGroup))
            if (headerAction != null && !forceExpanded) {
                // Renders the action half regardless; canToggle decides whether the chevron half
                // comes with it (see SplitExpandButton).
                SplitExpandButton(
                    action = headerAction, expanded = expanded, onToggle = onToggle, canToggle = canToggle,
                    onChevronPressChange = onChevronPressChange,
                )
            } else if (canToggle && !forceExpanded) {
                // Gated on canToggle so a pebble with nothing to disclose draws no chevron.
                MorphExpandButton(expanded = expanded, onToggle = onToggle, onPressChange = onChevronPressChange)
            }
        }
        }
        })
    }
}

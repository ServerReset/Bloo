package com.bloo.uicommon




/** The pebble header row, split out of PebbleShell.kt. */

import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * The pebble's header row: glyph, title, summary, and at the far end the split action button or the
 * chevron.
 */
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
            // the action is its symbol at the end. Stacked in the middle of a full pill, the card swelled into an egg.
            Row(
                Modifier.weight(1f).semantics(mergeDescendants = false) { contentDescription = title },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GapRow),
            ) {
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
                if (!forceExpanded) {
                    SplitExpandButton(
                        action = headerAction.copy(label = "", contentDescription = headerAction.contentDescription ?: headerAction.label),
                        expanded = expanded, onToggle = onToggle, canToggle = canToggle, onChevronPressChange = onChevronPressChange,
                    )
                }
            }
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
        val wordWidth = maxOf(
            rememberTwoLineWidth(title, titleStyle.copy(fontWeight = FontWeight.Bold)),
            summary?.let { rememberTwoLineWidth(it, SecondaryTextStyle().copy(fontWeight = FontWeight.Medium)) } ?: BlooSize.Zero,
        )
        // The controls at their smallest (icons only) behind the gap that separates them.
        // A compacted button is as wide as it is tall, plus its padding: about a gap more than a target.
        val button = ButtonTargetHeight + GapGroup
        // Where the screen has a pinned slot, an open card carries the button that moves it there or back.
        val pin = LocalPebblePin.current?.takeIf { it.pinned || expanded }
        val controls = (if (headerAction != null && canToggle) button * 2 + BlooSize.SplitSeam else button) + (if (pin != null) button else BlooSize.Zero)
        FitOrStack(startMin = wordWidth, endMin = GapGroup + controls, modifier = Modifier.weight(1f), centerStacked = true, stackedSpacing = GapRow, onStacked = { stacked = it }, start = {
        Column(Modifier.fillMaxWidth()) {
            PebbleTitleRow(
                title = title, expanded = expanded, growTitleOnExpand = growTitleOnExpand, titleColor = titleColor,
                largeTitle = largeHeader,
                titleTrailing = titleTrailing, titleTrailingAtEnd = titleTrailingAtEnd,
            )
            if (summary != null) {
                AnimatedSwap(summary, label = "pebbleSummary") { s -> RollingNumber(
                    s,
                    style = SecondaryTextStyle(),
                    fontWeight = FontWeight.Medium,
                    color = mutedContentColor(),
                    // A narrow card wraps between words rather than cutting the line.
                    maxLines = 2,
                ) }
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
            visible = pin != null || (!forceExpanded && (headerAction != null || canToggle)),
            enter = fadeIn(effects) + expandHorizontally(effectsSize),
            exit = fadeOut(effects) + shrinkHorizontally(effectsSize),
        ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
        // Gap between the weighted text column and the trailing control.
        Spacer(Modifier.width(GapGroup))
            if (pin != null) {
                MorphIconButton(onClick = { haptics?.click(); pin.onToggle() }, description = pin.label, filled = pin.pinned) {
                    BlooIcon(if (pin.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, size = IconSize.Row)
                }
                if (!forceExpanded) Spacer(Modifier.width(GapRow))
            }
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

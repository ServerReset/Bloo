package com.bloo.bluelink.ui

import com.bloo.uicommon.PebbleHeaderAction
import com.bloo.uicommon.SplitExpandButton

import com.bloo.bluelink.design.DsNumber
import com.bloo.uicommon.mutedContentColor

import com.bloo.uicommon.AnimatedSwap

/** The pebble header row, split out of PebbleShell.kt. */

import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.SecondaryTextStyle
import kotlin.math.max
import com.bloo.uicommon.MotionShort
import com.bloo.uicommon.ButtonIconGap
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.PebbleTitleRow
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.lowPowerCalm

/**
 * Minimum width left for the title before the action button. Zero on purpose: the weighted title
 * already yields, and any fixed floor forces icon-only on a narrow card.
 */
private val HeaderActionTitleFloor = 0.dp

/**
 * The pebble's header row: glyph, title, summary, and at the far end the split action button or the
 * chevron.
 */
@Composable
internal fun PebbleHeaderRow(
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
    rowWidthDp: Dp,
    onMeasured: (heightPx: Int, widthDp: Dp) -> Unit,
    onChevronPressChange: (Boolean) -> Unit,
    /** A floating card: the icon is the chevron's height and the title a size up. */
    largeHeader: Boolean = false,
) {
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    // Header: tap toggles, long-press drags to reorder; the action button and chevron handle their own clicks.
    // headerActionMaxWidth is the row less what sits outside the action (padding, glyph, gap, title floor, chevron
    // padding), kept tight so the action keeps its label while there is room.
    val headerActionMaxWidth = (
        rowWidthDp - 12.dp - 18.dp - ButtonIconGap - 8.dp - 10.dp - HeaderActionTitleFloor
        ).coerceAtLeast(0.dp)
    Row(
        Modifier.fillMaxWidth()
            // Feeds collapsedCorner (this row's height is the stable collapsed card height) and headerActionMaxWidth.
            .onSizeChanged {
                onMeasured(it.height, with(density) { it.width.toDp() })
            }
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
            .heightIn(min = PebbleHeaderHeight)
            // Asymmetric padding: PebbleContentInset left, GapGroup right.
            .padding(start = PebbleContentInset, end = GapGroup, top = GapRow, bottom = GapRow),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Tinted with [titleColor]; takeOrElse because Unspecified would draw an untinted raw vector.
        // A floating card has no icon; icon and gap ease out with the title's size change so the name glides over.
        val iconT by animateFloatAsState(
            targetValue = if (largeHeader) 0f else 1f,
            animationSpec = lowPowerCalm(Spring.StiffnessLow),
            label = "pebbleHeaderIcon",
        )
        Box(Modifier.width(20.dp * iconT).height(20.dp).clipToBounds(), contentAlignment = Alignment.Center) {
            com.bloo.uicommon.BlooIcon(icon, modifier = Modifier.size(com.bloo.uicommon.IconSize.Row).graphicsLayer { alpha = iconT }, size = com.bloo.uicommon.IconSize.Standard, tint = titleColor.takeOrElse { LocalContentColor.current })
        }
        // ButtonIconGap: the standard icon-then-label gap, eased with the icon.
        Spacer(Modifier.width(ButtonIconGap * iconT))
        Column(Modifier.weight(1f)) {
            PebbleTitleRow(
                title = title, expanded = expanded, growTitleOnExpand = growTitleOnExpand, titleColor = titleColor,
                largeTitle = largeHeader,
                titleTrailing = titleTrailing, titleTrailingAtEnd = titleTrailingAtEnd,
            )
            if (summary != null) {
                AnimatedSwap(summary, label = "pebbleSummary") { s -> DsNumber(
                    s,
                    style = SecondaryTextStyle(),
                    weight = FontWeight.Medium,
                    color = mutedContentColor(),
                    maxLines = if (density.fontScale >= 1.3f) 2 else 1,
                ) }
            }
            headerContent?.invoke()
        }
        // AnimatedVisibility wraps the gap and control together so the trailing area slides/fades
        // as one unit when a single-setting pebble loses its chevron (inlineSettingInSimpleMode).
        AnimatedVisibility(
            visible = !forceExpanded && (headerAction != null || canToggle),
            enter = fadeIn(tween(MotionShort)) + expandHorizontally(tween(MotionShort)),
            exit = fadeOut(tween(MotionFast)) + shrinkHorizontally(tween(MotionFast)),
        ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
        // Gap between the weighted text column and the trailing control.
        Spacer(Modifier.width(GapGroup))
            if (headerAction != null) {
                // Renders the action half regardless; canToggle decides whether the chevron half
                // comes with it (see SplitExpandButton).
                SplitExpandButton(
                    action = headerAction, expanded = expanded, onToggle = onToggle, canToggle = canToggle,
                    modifier = Modifier.widthIn(max = headerActionMaxWidth),
                    onChevronPressChange = onChevronPressChange,
                )
            } else if (canToggle) {
                // Gated on canToggle so a pebble with nothing to disclose draws no chevron.
                MorphExpandButton(expanded = expanded, onToggle = onToggle, onPressChange = onChevronPressChange)
            }
        }
        }
    }
}

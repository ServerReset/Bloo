package com.bloo.bluelink.ui

import com.bloo.uicommon.GlassSurface

import com.bloo.bluelink.design.DsTextRole

import com.bloo.bluelink.design.DsText

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.lowPowerFloating
import com.bloo.uicommon.SecondaryTextStyle
import com.bloo.uicommon.rememberRelativeTime
import dev.chrisbanes.haze.HazeState
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.content
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider

/**
 * Small status-chip widgets: MetaChip, StatusChip, the update-available chip/dot/badge family,
 * LastUpdatedLabel, and ReorderableRows.
 */

/**
 * Uses the floating-pill rim/shadow treatment, with a NEUTRAL fill (plain black/white by theme)
 * rather than a theme role like `surfaceContainerHighest`: dynamic palettes tint those with the
 * seed colour, and `surfaceContainerHigh` without a rim is invisible on the dark dual-car header.
 */
@Composable
internal fun MetaChip(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, hazeState: HazeState? = null) {
    // GlassSurface (GlassChrome.kt): hazeState comes from the hero header's screen-level HazeState
    // for a real backdrop blur; callers without one fall back to the plain tint.
    GlassSurface(
        shape = CircleShape,
        modifier = modifier,
        hazeState = hazeState,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        // Small and numerous: a plain cheap blur, not the full liquid refraction (see GlassSurface).
    ) {
        Row(Modifier.padding(horizontal = GapRow, vertical = GapHairline), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                com.bloo.uicommon.BlooIcon(icon, size = com.bloo.uicommon.IconSize.Chip)
                Spacer(Modifier.width(GapHairline))
            }
            DsText(text, role = DsTextRole.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * The tinted sibling of [MetaChip]: a pill for a LIVE status readout whose colour carries meaning
 * (AutoLock's detection state, [SettingsHeroCard]'s update-check result).
 */
@Composable
internal fun StatusChip(text: String, tint: Color, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    StatusChip(tint = tint, modifier = modifier, icon = icon) { DsText(text) }
}

/**
 * [StatusChip] with the label as a slot, for callers that animate the text itself. Style and tint
 * are applied through LocalContentColor / LocalTextStyle so they match a static chip.
 */
@Composable
internal fun StatusChip(tint: Color, modifier: Modifier = Modifier, icon: ImageVector? = null, label: @Composable () -> Unit) {
    Row(
        modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = com.bloo.uicommon.BlooAlpha.BadgeFill))
            .padding(horizontal = GapGroup, vertical = GapRow),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            com.bloo.uicommon.BlooIcon(icon, size = com.bloo.uicommon.IconSize.Inline, tint = tint)
            Spacer(Modifier.width(GapRow))
        }
        CompositionLocalProvider(
            LocalContentColor provides tint,
            LocalTextStyle provides
                MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        ) {
            label()
        }
    }
}

/**
 * The "there's something new" dot on the top-end corner of update cards ([SettingsHeroCard],
 * [UpdateAvailableTile]), applied via [Modifier.updateAvailableBadge]. A plain dot, not a count.
 */
@Composable
private fun UpdateAvailableDot(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(12.dp)
            .background(UpdateAvailableAmber, CircleShape)
            // A hairline ring in the card's tone, so the dot's edge stands apart from whatever is behind the card's corner.
            .border(2.dp, MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
    )
}

/**
 * Wraps [content] in a [Box] and overlays [UpdateAvailableDot] on its top-end corner, scaling
 * in/out as [visible] flips. [animateSize] animates the content's height; it goes on the content, not the box, because
 * animateContentSize clips to its bounds and the dot sits just outside the card's corner.
 */
@Composable
internal fun UpdateBadgedCard(
    visible: Boolean,
    modifier: Modifier = Modifier,
    animateSize: androidx.compose.animation.core.FiniteAnimationSpec<androidx.compose.ui.unit.IntSize>? = null,
    content: @Composable () -> Unit,
) {
    Box(modifier) {
        if (animateSize != null) Box(Modifier.animateContentSize(animateSize)) { content() } else content()
        androidx.compose.animation.AnimatedVisibility(
            visible = visible,
            enter = androidx.compose.animation.scaleIn(
                lowPowerFloating(),
            ) + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.scaleOut() + androidx.compose.animation.fadeOut(),
            // On the card's rounded corner, not the corner of its bounding box: a pill's box corner is empty space, and the dot
            // floated beside the card there. 6 dp in sits on a collapsed pebble's curve and just inside an open one's.
            modifier = Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 6.dp),
        ) {
            UpdateAvailableDot()
        }
    }
}

@Composable
internal fun LastUpdatedLabel(fetchedAt: Long?, modifier: Modifier = Modifier, hazeState: HazeState? = null) {
    val rel = rememberRelativeTime(fetchedAt) ?: return
    MetaChip("Updated $rel", modifier, icon = Icons.Filled.Refresh, hazeState = hazeState)
}

/**
 * A vertical list whose items reorder by long-pressing the [dragHandle] and dragging; the order is
 * committed via [onReorder] on drop. A plain Column, meant for an existing scroll container.
 */

package com.bloo.uicommon

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import dev.chrisbanes.haze.HazeState

@Composable
fun MetaChip(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, hazeState: HazeState? = null, onClick: (() -> Unit)? = null) {
    // GlassSurface (GlassChrome.kt): hazeState comes from the hero header's screen-level HazeState
    // for a real backdrop blur; callers without one fall back to the plain tint.
    GlassSurface(
        shape = CircleShape,
        modifier = modifier,
        hazeState = hazeState,
        onClick = onClick,
        contentDescription = if (onClick != null) text else null,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        // Small and numerous: a plain cheap blur, not the full liquid refraction (see GlassSurface).
    ) {
        if (text.isEmpty() && icon != null) {
            // The icon alone is a button in its own right: a true circle, the glyph in its middle, big enough to hit.
            androidx.compose.foundation.layout.Box(Modifier.size(com.bloo.uicommon.BlooSize.IconChip), contentAlignment = Alignment.Center) {
                com.bloo.uicommon.BlooIcon(icon, size = com.bloo.uicommon.IconSize.Feature)
            }
        } else Row(Modifier.padding(horizontal = GapRow, vertical = GapHairline), verticalAlignment = Alignment.CenterVertically) {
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
fun StatusChip(text: String, tint: Color, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    StatusChip(tint = tint, modifier = modifier, icon = icon) { DsText(text) }
}

/**
 * [StatusChip] with the label as a slot, for callers that animate the text itself. Style and tint
 * are applied through LocalContentColor / LocalTextStyle so they match a static chip.
 */
@Composable
fun StatusChip(tint: Color, modifier: Modifier = Modifier, icon: ImageVector? = null, label: @Composable () -> Unit) {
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
